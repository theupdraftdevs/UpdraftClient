// Loads the modular Updraft mod runtime into an isolated browser-like sandbox
// and returns the `updraftModRuntime` object. Node's vm context gives us
// TextDecoder/DataView/Blob/Response/DecompressionStream/ArrayBuffer.
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const runtimeDir = path.join(__dirname, '..', '..', 'src', 'teavm', 'javascript', 'runtime');

function runtimeFiles() {
  return fs.readdirSync(runtimeDir)
    .filter((name) => name.endsWith('.js'))
    .sort();
}

function createSandbox(extra = {}) {
  const sandbox = {
    console,
    TextDecoder,
    TextEncoder,
    ArrayBuffer,
    DataView,
    Uint8Array,
    Uint8ClampedArray,
    Int8Array,
    Uint16Array,
    Int16Array,
    Uint32Array,
    Int32Array,
    Float32Array,
    Float64Array,
    BigInt64Array,
    BigUint64Array,
    Blob,
    Response,
    DecompressionStream,
    CompressionStream,
    Object,
    Array,
    JSON,
    Math,
    Date,
    BigInt,
    Promise,
    Error,
    TypeError,
    RangeError,
    SyntaxError,
    String,
    Number,
    Boolean,
    RegExp,
    Symbol,
    Map,
    Set,
    WeakMap,
    WeakSet,
    parseInt,
    parseFloat,
    isNaN,
    setTimeout,
    clearTimeout,
    ...extra
  };
  sandbox.self = sandbox;
  sandbox.window = sandbox;
  sandbox.globalThis = sandbox;
  return sandbox;
}

function loadRuntime(extra) {
  const sandbox = createSandbox(extra);
  const context = vm.createContext(sandbox);
  for (const name of runtimeFiles()) {
    const file = path.join(runtimeDir, name);
    const source = fs.readFileSync(file, 'utf8');
    try {
      vm.runInContext(source, context, { filename: file });
    } catch (error) {
      error.message = name + ': ' + error.message;
      throw error;
    }
  }
  if (!sandbox.updraftModRuntime) throw new Error('runtime was not installed on root.updraftModRuntime');
  return { sandbox, runtime: sandbox.updraftModRuntime, context };
}

module.exports = { loadRuntime, createSandbox, runtimeFiles, runtimeDir };
