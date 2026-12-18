import { useEffect, useState } from 'react'
import * as api from './api.js'
import { EXAMPLES } from './examples.js'

const VERDICT_LABEL = {
  ACCEPTED: 'Bestanden',
  WRONG_ANSWER: 'Falsche Ausgabe',
  TIME_LIMIT: 'Zeitlimit',
  MEMORY_LIMIT: 'Speicherlimit',
  RUNTIME_ERROR: 'Laufzeitfehler',
  COMPILE_ERROR: 'Syntaxfehler',
  OUTPUT_LIMIT: 'Ausgabelimit',
}

function VerdictBadge({ verdict }) {
  if (!verdict) return <span className="badge pending">wird bewertet …</span>
  return <span className={`badge ${verdict === 'ACCEPTED' ? 'ok' : 'fail'}`}>{VERDICT_LABEL[verdict] ?? verdict}</span>
}

export default function App() {
  const [tab, setTab] = useState('student')
  const [assignments, setAssignments] = useState([])
  const [assignmentId, setAssignmentId] = useState('')
  const [error, setError] = useState(null)

  const reload = () =>
    api.getAssignments()
      .then((list) => {
        setAssignments(list)
        setAssignmentId((current) => current || list[0]?.id || '')
      })
      .catch((e) => setError(`course-service nicht erreichbar: ${e.message}`))

  useEffect(() => { reload() }, [])

  const assignment = assignments.find((a) => a.id === assignmentId)

  return (
    <div className="page">
      <header>
        <h1>StudGrade</h1>
        <nav>
          <button className={tab === 'student' ? 'active' : ''} onClick={() => setTab('student')}>Studierende</button>
          <button className={tab === 'teacher' ? 'active' : ''} onClick={() => setTab('teacher')}>Lehrende</button>
        </nav>
      </header>
      {error && <p className="error">{error}</p>}

      <label className="row">
        Aufgabe
        <select value={assignmentId} onChange={(e) => setAssignmentId(e.target.value)}>
          {assignments.map((a) => <option key={a.id} value={a.id}>{a.title}</option>)}
        </select>
      </label>

      {assignment && (
        <section className="card">
          <h2>{assignment.title}</h2>
          <p>{assignment.description}</p>
          <p className="muted">Python · Zeitlimit {assignment.timeLimitMs} ms · Speicherlimit {assignment.memoryLimitMb} MB</p>
        </section>
      )}

      {tab === 'student'
        ? assignment && <StudentView assignment={assignment} />
        : <TeacherView assignment={assignment} onCreated={(a) => { reload(); setAssignmentId(a.id) }} />}
    </div>
  )
}

function StudentView({ assignment }) {
  const [studentId, setStudentId] = useState('s-0001')
  const [code, setCode] = useState(EXAMPLES['Richtig'])
  const [submissions, setSubmissions] = useState([]) // newest first
  const [error, setError] = useState(null)

  const update = (result) =>
    setSubmissions((list) => list.map((s) => (s.submissionId === result.submissionId ? { ...s, ...result } : s)))

  async function onSubmit() {
    setError(null)
    const started = performance.now()
    try {
      const { submissionId } = await api.submit(assignment.id, studentId, code)
      const ackMs = Math.round(performance.now() - started)
      setSubmissions((list) => [{ submissionId, ackMs, started }, ...list])
      api.watchResult(submissionId, (result) => {
        if (result.status === 'JUDGED') result.totalMs = Math.round(performance.now() - started)
        update(result)
      })
    } catch (e) {
      setError(e.message)
    }
  }

  async function onFile(e) {
    const file = e.target.files[0]
    if (file) setCode(await file.text())
  }

  return (
    <>
      <section className="card">
        <h2>Code abgeben</h2>
        <div className="examples">
          Beispiele:
          {Object.keys(EXAMPLES).map((name) => (
            <button key={name} onClick={() => setCode(EXAMPLES[name])}>{name}</button>
          ))}
        </div>
        <textarea value={code} onChange={(e) => setCode(e.target.value)} rows={8} spellCheck={false} />
        <div className="row">
          <label>Matrikelnr. <input value={studentId} onChange={(e) => setStudentId(e.target.value)} /></label>
          <label>oder Datei <input type="file" accept=".py" onChange={onFile} /></label>
          <button className="primary" onClick={onSubmit}>Abgeben</button>
        </div>
        {error && <p className="error">{error}</p>}
      </section>

      {submissions.map((s) => <SubmissionCard key={s.submissionId} s={s} />)}
    </>
  )
}

function SubmissionCard({ s }) {
  return (
    <section className="card">
      <div className="row spread">
        <h3>Abgabe <code>{s.submissionId.slice(0, 8)}</code></h3>
        <VerdictBadge verdict={s.verdict} />
      </div>
      <p className="muted">
        Bestätigung nach {s.ackMs} ms
        {s.totalMs != null && <> · Ergebnis live nach {s.totalMs} ms · {s.passed}/{s.total} Testfälle · Worker {s.workerId}</>}
      </p>
      {s.compileOutput && <pre className="stderr">{s.compileOutput}</pre>}
      {s.testCases?.length > 0 && (
        <table>
          <thead><tr><th>Testfall</th><th>Ergebnis</th><th>Zeit</th><th>Erwartet</th><th>Ausgabe</th></tr></thead>
          <tbody>
            {s.testCases.map((t) => (
              <tr key={t.name}>
                <td>{t.name}{t.hidden && ' (versteckt)'}</td>
                <td><VerdictBadge verdict={t.verdict} /></td>
                <td>{t.timeMs} ms</td>
                <td><pre>{t.hidden ? '–' : t.expectedOutput}</pre></td>
                <td><pre>{t.hidden ? '–' : (t.actualOutput || '')}{t.stderr && <span className="stderr">{'\n' + t.stderr}</span>}</pre></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}

function TeacherView({ assignment, onCreated }) {
  const [form, setForm] = useState({ title: '', description: '', timeLimitMs: 2000, memoryLimitMb: 64 })
  const [testCase, setTestCase] = useState({ input: '', expectedOutput: '', hidden: false })
  const [testCases, setTestCases] = useState([])
  const [results, setResults] = useState([])
  const [error, setError] = useState(null)

  const load = () => {
    if (!assignment) return
    api.getTestCases(assignment.id).then(setTestCases).catch((e) => setError(e.message))
    api.getResults(assignment.id).then(setResults).catch((e) => setError(e.message))
  }
  useEffect(load, [assignment?.id])

  const create = () =>
    api.createAssignment({ ...form, timeLimitMs: Number(form.timeLimitMs), memoryLimitMb: Number(form.memoryLimitMb) })
      .then(onCreated).catch((e) => setError(e.message))

  const add = () =>
    api.addTestCase(assignment.id, testCase)
      .then(() => { setTestCase({ input: '', expectedOutput: '', hidden: false }); load() })
      .catch((e) => setError(e.message))

  return (
    <>
      {error && <p className="error">{error}</p>}
      {assignment && (
        <section className="card">
          <div className="row spread"><h2>Testfälle</h2><button onClick={load}>Aktualisieren</button></div>
          <table>
            <thead><tr><th>Name</th><th>Eingabe</th><th>Erwartete Ausgabe</th></tr></thead>
            <tbody>
              {testCases.map((t) => (
                <tr key={t.name}>
                  <td>{t.name}{t.hidden && ' (versteckt)'}</td>
                  <td><pre>{t.input ?? '–'}</pre></td>
                  <td><pre>{t.expectedOutput ?? '–'}</pre></td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="row">
            <textarea placeholder="Eingabe (stdin)" value={testCase.input} rows={2}
              onChange={(e) => setTestCase({ ...testCase, input: e.target.value })} />
            <textarea placeholder="Erwartete Ausgabe (stdout)" value={testCase.expectedOutput} rows={2}
              onChange={(e) => setTestCase({ ...testCase, expectedOutput: e.target.value })} />
            <label><input type="checkbox" checked={testCase.hidden}
              onChange={(e) => setTestCase({ ...testCase, hidden: e.target.checked })} /> versteckt</label>
            <button onClick={add}>Testfall hinzufügen</button>
          </div>

          <h2>Ergebnisse aller Abgaben</h2>
          <table>
            <thead><tr><th>Abgabe</th><th>Matrikelnr.</th><th>Ergebnis</th><th>Punkte</th><th>Worker</th></tr></thead>
            <tbody>
              {results.map((r) => (
                <tr key={r.submissionId}>
                  <td><code>{r.submissionId.slice(0, 8)}</code></td>
                  <td>{r.studentId}</td>
                  <td><VerdictBadge verdict={r.verdict} /></td>
                  <td>{r.passed}/{r.total}</td>
                  <td>{r.workerId}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      <section className="card">
        <h2>Neue Aufgabe</h2>
        <div className="form">
          <input placeholder="Titel" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <textarea placeholder="Beschreibung" value={form.description} rows={2}
            onChange={(e) => setForm({ ...form, description: e.target.value })} />
          <label>Zeitlimit (ms) <input type="number" value={form.timeLimitMs}
            onChange={(e) => setForm({ ...form, timeLimitMs: e.target.value })} /></label>
          <label>Speicherlimit (MB) <input type="number" value={form.memoryLimitMb}
            onChange={(e) => setForm({ ...form, memoryLimitMb: e.target.value })} /></label>
          <button className="primary" onClick={create}>Aufgabe anlegen</button>
        </div>
      </section>
    </>
  )
}
