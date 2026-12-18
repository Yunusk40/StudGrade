async function json(res) {
  if (!res.ok) {
    const text = await res.text()
    throw new Error(`${res.status} ${text}`)
  }
  return res.json()
}

export const getAssignments = () => fetch('/api/courses/assignments').then(json)

export const getTestCases = (id) => fetch(`/api/courses/assignments/${id}/testcases`).then(json)

export const createAssignment = (body) =>
  fetch('/api/courses/assignments', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }).then(json)

export const addTestCase = (id, body) =>
  fetch(`/api/courses/assignments/${id}/testcases`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }).then(json)

export function submit(assignmentId, studentId, code) {
  const form = new FormData()
  form.append('assignmentId', assignmentId)
  form.append('studentId', studentId)
  form.append('file', new Blob([code], { type: 'text/x-python' }), 'main.py')
  return fetch('/api/submissions/submissions', { method: 'POST', body: form }).then(json)
}

export const getResults = (assignmentId) =>
  fetch(`/api/results/results?assignmentId=${assignmentId}`).then(json)

/** Server-Sent Events: calls onResult for every update until the result is final. */
export function watchResult(submissionId, onResult) {
  const source = new EventSource(`/api/results/results/${submissionId}/stream`)
  source.addEventListener('result', (e) => {
    const result = JSON.parse(e.data)
    onResult(result)
    if (result.status === 'JUDGED') source.close()
  })
  source.onerror = () => {
    // the server closes the stream when the result is final; reconnects are handled by EventSource
  }
  return () => source.close()
}
