const test = require('node:test');
const assert = require('node:assert/strict');
const { loadRuntime } = require('./harness');
const { readClass } = require('./fixtures');

function makeRuntime(options = {}) {
  const { runtime } = loadRuntime();
  const logs = [];
  const jr = runtime.createJavaRuntime({
    log: (message) => logs.push(message),
    ...options
  });
  for (const name of ['fixtures.Counter', 'fixtures.InterpSample', 'fixtures.Callback', 'fixtures.LambdaSample']) {
    jr.addClassBuffer(readClass(name), name);
  }
  return { runtime, jr, logs };
}

function call(jr, name, descriptor, args = []) {
  return jr.invokeStaticByName('fixtures/InterpSample', name, descriptor, args);
}

test.describe('Java type descriptors', () => {
  test('parses field and method descriptors', () => {
    const { runtime } = makeRuntime();
    const types = runtime.javaTypes;
    const field = types.parseFieldDescriptor('[[Ljava/lang/String;');
    assert.equal(field.descriptor, '[[Ljava/lang/String;');
    assert.equal(field.slotSize, 1);
    const method = types.parseMethodDescriptor('(IJLjava/lang/String;D)[I');
    assert.deepEqual(Array.from(method.params), ['I', 'J', 'Ljava/lang/String;', 'D']);
    assert.equal(method.returnType, '[I');
    assert.equal(method.paramSlots, 6);
    assert.equal(types.slotSize('J'), 2);
    assert.equal(types.slotSize('D'), 2);
    assert.equal(types.stackType('Z'), 'I');
    assert.equal(types.stackType('[I'), 'L');
    assert.throws(() => types.parseMethodDescriptor('(I'), /Invalid method descriptor/);
  });
});

test.describe('interpreter arithmetic and control flow', () => {
  test('adds ints and multiplies longs', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'add', '(II)I', [2, 40]), 42);
    assert.equal(call(jr, 'add', '(II)I', [2147483647, 1]), -2147483648);
    assert.equal(call(jr, 'mulLong', '(JJ)J', [123456789n, 1000n]), 123456789000n);
    assert.equal(call(jr, 'longConstant', '()J'), 0x1122334455667788n);
  });

  test('runs loops and recursion', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'sumTo', '(I)I', [100]), 5050);
    assert.equal(call(jr, 'factorial', '(I)I', [6]), 720);
    assert.equal(call(jr, 'fib', '(I)I', [15]), 610);
  });

  test('handles int and string switches', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'switchValue', '(I)I', [1]), 10);
    assert.equal(call(jr, 'switchValue', '(I)I', [5]), 50);
    assert.equal(call(jr, 'switchValue', '(I)I', [9]), -1);
    assert.equal(call(jr, 'stringSwitch', '(Ljava/lang/String;)I', ['a']), 1);
    assert.equal(call(jr, 'stringSwitch', '(Ljava/lang/String;)I', ['bb']), 2);
    assert.equal(call(jr, 'stringSwitch', '(Ljava/lang/String;)I', ['zzz']), 0);
  });

  test('enforces an instruction budget and call-depth limit', () => {
    const { jr } = makeRuntime({ limits: { maxInstructions: 1000 } });
    assert.throws(() => call(jr, 'fib', '(I)I', [30]), /Instruction budget exceeded/);

    const bounded = makeRuntime({ limits: { maxCallDepth: 8 } });
    assert.throws(() => call(bounded.jr, 'fib', '(I)I', [30]), /Call depth limit exceeded/);
  });
});

test.describe('interpreter arrays and strings', () => {
  test('allocates and iterates arrays', () => {
    const { jr } = makeRuntime();
    const array = call(jr, 'makeArray', '(I)[I', [5]);
    assert.deepEqual(Array.from(array.data), [0, 1, 4, 9, 16]);
    assert.equal(call(jr, 'arraySum', '([I)I', [array]), 30);
  });

  test('supports multi-dimensional arrays', () => {
    const { jr } = makeRuntime();
    const matrix = call(jr, 'makeMatrix', '(I)[[I', [3]);
    assert.equal(matrix.data.length, 3);
    assert.deepEqual(Array.from(matrix.data[2].data), [6, 7, 8]);
    assert.equal(call(jr, 'matrixSum', '([[I)I', [matrix]), 36);
  });

  test('creates captured lambdas and invokes static method references', () => {
    const { jr } = makeRuntime();
    assert.equal(jr.invokeStaticByName('fixtures/LambdaSample', 'capturedValue', '(I)I', [5]), 12);
    assert.equal(jr.invokeStaticByName('fixtures/LambdaSample', 'staticMethodReference', '(I)I', [6]), 12);
  });

  test('evaluates string concatenation through invokedynamic', () => {
    const { jr } = makeRuntime();
    assert.equal(
      call(jr, 'concat', '(Ljava/lang/String;IJD)Ljava/lang/String;',
        ['x', 7, 123456789n, 3.14]),
      'x:7:123456789:3.14'
    );
    assert.equal(call(jr, 'describe', '(I)Ljava/lang/String;', [42]), 'value=42');
    assert.equal(call(jr, 'joinValues', '([Ljava/lang/String;)Ljava/lang/String;',
      [{ __javaArray: true, type: '[Ljava/lang/String;', data: ['a', 'b', 'c'] }]), 'a,b,c,');
  });

  test('reads string length and characters', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'stringLength', '(Ljava/lang/String;)I', ['hello']), 5);
    assert.equal(call(jr, 'charAt', '(Ljava/lang/String;I)C', ['hello', 1]), 'e'.charCodeAt(0));
    assert.throws(() => call(jr, 'charAt', '(Ljava/lang/String;I)C', ['hi', 5]), /StringIndexOutOfBounds/);
  });

  test('parses numbers with Integer.parseInt', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'parseAndDouble', '(Ljava/lang/String;)I', ['21']), 42);
    assert.throws(() => call(jr, 'parseAndDouble', '(Ljava/lang/String;)I', ['nope']), /NumberFormatException/);
  });
});

test.describe('interpreter objects, fields and exceptions', () => {
  test('constructs objects and dispatches instance methods', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'counterCreateAndInc', '(I)I', [3]), 18);
    assert.equal(call(jr, 'counterToString', '(I)Ljava/lang/String;', [7]), 'Counter(7)');
  });

  test('stores and increments static fields', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'staticAccess', '()I'), 42);
    assert.equal(call(jr, 'staticAccess', '()I'), 42);
    assert.equal(jr.getStaticByName('fixtures/InterpSample', 'staticCounter', 'I'), 42);
  });

  test('handles try/catch/finally and custom exceptions', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'tryCatch', '(I)I', [4]), 25);
    assert.equal(call(jr, 'tryCatch', '(I)I', [0]), -2);
    assert.equal(jr.getStaticByName('fixtures/InterpSample', 'staticCounter', 'I'), 2);
    assert.equal(call(jr, 'catchCustom', '(I)I', [-1]), 999);
    assert.equal(call(jr, 'catchCustom', '(I)I', [5]), 5);
  });
});

test.describe('interpreter collections and math', () => {
  test('uses ArrayList through the host bindings', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'listSum', '(I)I', [5]), 10);
  });

  test('uses HashMap through the host bindings', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'mapSum', '(I)I', [5]), 10);
  });

  test('rounds with Math', () => {
    const { jr } = makeRuntime();
    assert.equal(call(jr, 'mathRound', '(D)D', [3.14159]), 3.1);
  });
});
