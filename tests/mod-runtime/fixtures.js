// Compiles the Java fixtures used by the parser and interpreter tests. The
// fixtures are compiled once per run with the local JDK so the tests exercise
// real javac output rather than hand-written bytecode.
const fs = require('fs');
const path = require('path');
const os = require('os');
const { execFileSync, spawnSync } = require('child_process');

const root = path.join(__dirname, '..', '..');
const sourceDir = path.join(root, 'tests', 'fixtures', 'java');
// Node's test runner executes files in parallel worker processes. Keep each
// worker's javac output isolated so one compile cannot delete another's files.
const outDir = path.join(os.tmpdir(), 'updraft-mod-runtime-fixtures-' + process.pid);

function parseMajor(text) {
  const match = String(text || '').match(/(\d+)(?:\.(\d+))?/);
  if (!match) return 0;
  let major = Number(match[1]);
  if (major === 1 && match[2]) major = Number(match[2]);
  return major;
}

function javacMajor(candidate) {
  const result = spawnSync(candidate, ['-version'], { encoding: 'utf8' });
  if (result.error || result.status !== 0) return 0;
  return parseMajor((result.stdout || '') + ' ' + (result.stderr || ''));
}

// String concatenation only becomes an invokedynamic call site with JDK 9+.
// Prefer a modern javac (JAVA_HOME first, then PATH) so the invokedynamic tests
// exercise real bytecode; fall back to whatever javac is available.
function resolveJavac() {
  const exe = process.platform === 'win32' ? 'javac.exe' : 'javac';
  const candidates = [];
  if (process.env.JAVA_HOME) candidates.push(path.join(process.env.JAVA_HOME, 'bin', exe));
  candidates.push('javac');
  let fallback = null;
  for (const candidate of candidates) {
    const major = javacMajor(candidate);
    if (major >= 9) return candidate;
    if (major > 0 && fallback === null) fallback = candidate;
  }
  return fallback || 'javac';
}

const javac = resolveJavac();

function newestMtime(dir) {
  let newest = 0;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) newest = Math.max(newest, newestMtime(full));
    else newest = Math.max(newest, fs.statSync(full).mtimeMs);
  }
  return newest;
}

function compileFixtures() {
  const sources = [];
  (function walk(dir) {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) walk(full);
      else if (entry.name.endsWith('.java')) sources.push(full);
    }
  })(sourceDir);

  const marker = path.join(outDir, 'fixtures', 'ParserSample.class');
  const upToDate = fs.existsSync(marker) && fs.statSync(marker).mtimeMs >= newestMtime(sourceDir);
  if (!upToDate) {
    fs.rmSync(outDir, { recursive: true, force: true });
    fs.mkdirSync(outDir, { recursive: true });
    execFileSync(javac, ['-g', '-encoding', 'UTF-8', '-d', outDir, ...sources], {
      stdio: 'inherit'
    });
  }
  return outDir;
}

function classPath(className) {
  return path.join(compileFixtures(), ...className.split('.')) + '.class';
}

function readClass(className) {
  return new Uint8Array(fs.readFileSync(classPath(className)));
}

module.exports = { compileFixtures, classPath, readClass, outDir };
