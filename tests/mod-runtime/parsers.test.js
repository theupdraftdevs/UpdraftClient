const test = require('node:test');
const assert = require('node:assert/strict');
const { loadRuntime } = require('./harness');
const { readClass } = require('./fixtures');
const { buildZip, crc32 } = require('./zip-builder');

function newRuntime() {
  return loadRuntime().runtime;
}

function bytes(values) {
  return Uint8Array.from(values);
}

function findUtf8(classFile, value) {
  for (let i = 1; i < classFile.constantPool.length; i++) {
    const entry = classFile.constantPool[i];
    if (entry && entry.tag === 1 && entry.value === value) return i;
  }
  return -1;
}

test.describe('fabric.mod.json metadata', () => {
  test('accepts a complete descriptor', () => {
    const runtime = newRuntime();
    const metadata = runtime.parseMetadata(JSON.stringify({
      schemaVersion: 1,
      id: 'example_mod',
      version: '1.2.3',
      name: 'Example',
      environment: 'client',
      authors: ['Alice', { name: 'Bob', contact: { email: 'bob@example.com' } }],
      depends: { minecraft: '>=1.14', fabricloader: '>=0.14' },
      entrypoints: { main: ['com.example.ExampleMod', { value: 'com.example.Other', adapter: 'default' }] }
    }));
    assert.equal(metadata.id, 'example_mod');
    assert.equal(metadata.authors.length, 2);
    assert.equal(metadata.depends.minecraft, '>=1.14');
    assert.equal(metadata.entrypoints.main[1].adapter, 'default');
  });

  test('rejects invalid ids and schema versions', () => {
    const runtime = newRuntime();
    assert.throws(() => runtime.parseMetadata(JSON.stringify({ id: 'Bad Id', version: '1' })), /Invalid mod id/);
    assert.throws(() => runtime.parseMetadata(JSON.stringify({ schemaVersion: 2, id: 'ok', version: '1' })), /schemaVersion/);
    assert.throws(() => runtime.parseMetadata(JSON.stringify({ id: 'ok' })), /version/);
  });
});

test.describe('modified UTF-8', () => {
  test('decodes NUL and CESU-8 surrogate pairs', () => {
    const runtime = newRuntime();
    assert.equal(runtime.decodeModifiedUtf8(bytes([0x61, 0xc0, 0x80, 0x62])), 'a\u0000b');
    // U+1F603 encoded as the surrogate pair D83D DE03 (CESU-8).
    const emoji = bytes([0xed, 0xa0, 0xbd, 0xed, 0xb8, 0x83]);
    assert.equal(runtime.decodeModifiedUtf8(emoji), '\uD83D\uDE03');
    assert.equal(runtime.decodeModifiedUtf8(emoji), '😃');
  });

  test('rejects overlong and four-byte sequences', () => {
    const runtime = newRuntime();
    assert.throws(() => runtime.decodeModifiedUtf8(bytes([0xc1, 0x81])), /Overlong/);
    assert.throws(() => runtime.decodeModifiedUtf8(bytes([0xf0, 0x9f, 0x98, 0x83])), /Unsupported/);
    assert.throws(() => runtime.decodeModifiedUtf8(bytes([0xe0, 0x80, 0x80])), /Overlong/);
  });

  test('parses the strings javac writes into ParserSample', () => {
    const runtime = newRuntime();
    const classFile = runtime.parseClassFile(readClass('fixtures.ParserSample'));
    assert.equal(findUtf8(classFile, 'a\u0000b') >= 0, true);
    assert.equal(findUtf8(classFile, 'café 😃') >= 0, true);
  });
});

test.describe('class-file parsing', () => {
  test('parses fields, methods, annotations and versions', () => {
    const runtime = newRuntime();
    const classFile = runtime.parseClassFile(readClass('fixtures.ParserSample'));
    assert.equal(classFile.name, 'fixtures/ParserSample');
    assert.equal(classFile.superName, 'java/lang/Object');
    assert.ok(classFile.majorVersion >= 45);
    assert.ok(classFile.methods.some((method) => method.name === 'sumTo' && method.code));
    assert.ok(classFile.annotations.some((annotation) => annotation.descriptor === 'Lfixtures/Marker;'));
    const greeting = classFile.methods.find((method) => method.name === 'makeGreeting');
    assert.ok(greeting.annotations.some((annotation) => annotation.descriptor === 'Lfixtures/Marker;'));
  });

  test('rejects truncated class files', () => {
    const runtime = newRuntime();
    const original = readClass('fixtures.ParserSample');
    assert.throws(() => runtime.parseClassFile(original.slice(0, original.length - 4)), /Truncated|Malformed|Unexpected|out of bounds/);
  });
});

test.describe('constant-pool resolution', () => {
  test('resolves strings, classes, members, longs and doubles', () => {
    const runtime = newRuntime();
    const classFile = runtime.parseClassFile(readClass('fixtures.ParserSample'));

    let stringIndex = -1;
    let classIndex = -1;
    let longIndex = -1;
    let doubleIndex = -1;
    let initIndex = -1;
    let dynamicIndex = -1;
    for (let i = 1; i < classFile.constantPool.length; i++) {
      const entry = classFile.constantPool[i];
      if (!entry) continue;
      if (entry.tag === 8 && runtime.resolveConstant(classFile, i).value === 'negative') stringIndex = i;
      if (entry.tag === 7 && runtime.resolveConstant(classFile, i).name === 'java/lang/Object') classIndex = i;
      if (entry.tag === 5) longIndex = i;
      if (entry.tag === 6) doubleIndex = i;
      if (entry.tag === 10) {
        const ref = runtime.resolveConstant(classFile, i);
        if (ref.owner === 'java/lang/Object' && ref.name === '<init>') initIndex = i;
      }
      if (entry.tag === 18) dynamicIndex = i;
    }

    assert.ok(stringIndex > 0);
    const stringValue = runtime.resolveConstant(classFile, stringIndex);
    assert.equal(stringValue.kind, 'string');
    assert.equal(stringValue.value, 'negative');
    const classValue = runtime.resolveConstant(classFile, classIndex);
    assert.equal(classValue.kind, 'class');
    assert.equal(classValue.name, 'java/lang/Object');
    assert.equal(runtime.resolveConstant(classFile, longIndex), 0x1122334455667788n);
    assert.ok(Math.abs(runtime.resolveConstant(classFile, doubleIndex) - 3.141592653589793) < 1e-12);
    const init = runtime.resolveConstant(classFile, initIndex);
    assert.equal(init.kind, 'method');
    assert.equal(init.descriptor, '()V');
    const dynamic = runtime.resolveConstant(classFile, dynamicIndex);
    assert.equal(dynamic.kind, 'invokeDynamic');
    assert.equal(dynamic.name, 'makeConcatWithConstants');
    assert.equal(typeof dynamic.bootstrapIndex, 'number');
  });

  test('rejects out-of-range and mistyped references', () => {
    const runtime = newRuntime();
    const classFile = runtime.parseClassFile(readClass('fixtures.ParserSample'));
    assert.throws(() => runtime.resolveConstant(classFile, 0), /Invalid constant pool reference/);
    assert.throws(() => runtime.resolveConstant(classFile, classFile.constantPool.length + 5), /Invalid constant pool reference/);
    assert.throws(() => runtime.constantClassName(classFile, 1), /not a class|not UTF-8/);
  });
});

test.describe('bytecode decoding', () => {
  test('decodes real methods and validates every branch', () => {
    const runtime = newRuntime();
    const classFile = runtime.parseClassFile(readClass('fixtures.ParserSample'));
    for (const method of classFile.methods) {
      if (!method.code) continue;
      const instructions = runtime.decodeBytecode(method.code.bytes);
      runtime.validateExceptionTable(method.code, instructions);
      assert.ok(instructions.length > 0);
      for (const instruction of instructions) {
        if (instruction.target !== null) {
          assert.ok(instructions.some((other) => other.offset === instruction.target));
        }
      }
    }
  });

  test('rejects branches into the middle of an instruction', () => {
    const runtime = newRuntime();
    // goto +1: target offset 1 is the branch operand, not an instruction boundary.
    assert.throws(() => runtime.decodeBytecode(bytes([0xa7, 0x00, 0x01])), /instruction boundary/);
  });

  test('rejects out-of-range branches', () => {
    const runtime = newRuntime();
    assert.throws(() => runtime.decodeBytecode(bytes([0xa7, 0x00, 0x10])), /instruction boundary/);
  });

  test('rejects unsorted lookupswitch pairs', () => {
    const runtime = newRuntime();
    const code = bytes([
      0xab, 0x00, 0x00, 0x00, // opcode + padding
      0x00, 0x00, 0x00, 0x00, // default target 0
      0x00, 0x00, 0x00, 0x02, // two pairs
      0x00, 0x00, 0x00, 0x05, 0x00, 0x00, 0x00, 0x00, // match 5 -> 0
      0x00, 0x00, 0x00, 0x03, 0x00, 0x00, 0x00, 0x00  // match 3 -> 0
    ]);
    assert.throws(() => runtime.decodeBytecode(code), /Unsorted lookupswitch/);
  });

  test('rejects unknown opcodes', () => {
    const runtime = newRuntime();
    assert.throws(() => runtime.decodeBytecode(bytes([0xfe])), /reserved JVM opcode/);
  });
});

test.describe('ZIP and CRC32 validation', () => {
  test('computes the standard CRC32 check value', () => {
    const runtime = newRuntime();
    assert.equal(runtime.crc32(Buffer.from('123456789', 'ascii')), 0xcbf43926);
  });

  test('reads a valid JAR and its metadata', async () => {
    const runtime = newRuntime();
    const metadata = JSON.stringify({ schemaVersion: 1, id: 'zip_mod', version: '1.0.0' });
    const jar = buildZip([
      { name: 'fabric.mod.json', data: metadata, method: 8 },
      { name: 'fixtures/ParserSample.class', data: readClass('fixtures.ParserSample'), method: 8 }
    ]);
    const parsed = await runtime.parseJar(jar);
    assert.equal(parsed.id, 'zip_mod');
  });

  test('rejects a CRC32 mismatch', async () => {
    const runtime = newRuntime();
    const data = Buffer.from(JSON.stringify({ id: 'crc_mod', version: '1.0.0' }));
    const jar = buildZip([{ name: 'fabric.mod.json', data, method: 0, crc: crc32(data) ^ 1 }]);
    await assert.rejects(runtime.parseJar(jar), /CRC32 mismatch/);
  });

  test('rejects a size mismatch', async () => {
    const runtime = newRuntime();
    const data = Buffer.from(JSON.stringify({ id: 'size_mod', version: '1.0.0' }));
    const jar = buildZip([{ name: 'fabric.mod.json', data, method: 0, uncompressedSize: data.length + 1 }]);
    await assert.rejects(runtime.parseJar(jar), /size/);
  });

  test('rejects unsafe paths and local/central name mismatches', () => {
    const runtime = newRuntime();
    const traversal = buildZip([{ name: '../evil.class', data: Buffer.from([1]) }]);
    assert.throws(() => runtime.readZipDirectory(traversal), /unsafe entry path/);
    const mismatch = buildZip([{ name: 'ok.txt', localName: 'other.txt', data: Buffer.from('x') }]);
    assert.throws(() => runtime.readZipDirectory(mismatch), /local and central names differ/);
  });

  test('inspects classes and validates branches and CRCs', async () => {
    const runtime = newRuntime();
    const classBytes = readClass('fixtures.ParserSample');
    const jar = buildZip([
      { name: 'fabric.mod.json', data: JSON.stringify({ id: 'inspect_mod', version: '1.0.0' }) },
      { name: 'fixtures/ParserSample.class', data: classBytes, method: 8 }
    ]);
    const classes = await runtime.inspectJar(jar);
    assert.equal(classes.length, 1);
    assert.equal(classes[0].name, 'fixtures/ParserSample');
    assert.ok(classes[0].methods.some((method) => method.name === 'sumTo'));

    const badJar = buildZip([
      { name: 'fabric.mod.json', data: JSON.stringify({ id: 'inspect_mod', version: '1.0.0' }) },
      { name: 'fixtures/ParserSample.class', data: classBytes, method: 8, crc: crc32(classBytes) ^ 1 }
    ]);
    await assert.rejects(runtime.inspectJar(badJar), /CRC32 mismatch/);
  });
});
