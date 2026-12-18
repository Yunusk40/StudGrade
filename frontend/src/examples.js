// Sample submissions for the demo assignment "Summe zweier Zahlen". Each one shows one verdict / sandbox limit.
export const EXAMPLES = {
  'Richtig': `a, b = map(int, input().split())
print(a + b)
`,
  'Falsche Ausgabe': `a, b = map(int, input().split())
print(a - b)
`,
  'Syntaxfehler': `a, b = map(int, input().split()
print(a + b)
`,
  'Endlosschleife (Zeitlimit)': `while True:
    pass
`,
  'Speicher fressen (Speicherlimit)': `data = []
while True:
    data.append(bytearray(10 * 1024 * 1024))
`,
  'Netzwerkzugriff (blockiert)': `import urllib.request
print(urllib.request.urlopen("https://example.com", timeout=3).status)
`,
  'Fork-Bomb (Prozesslimit)': `import os
while True:
    os.fork()
`,
  'Riesige Ausgabe (Ausgabelimit)': `while True:
    print("x" * 1000)
`,
}
