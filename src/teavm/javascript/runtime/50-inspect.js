(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_CLASS_FILES = 128;
  var MAX_CLASS_TOTAL = 33554432;

  function toArrayBuffer(input) {
    if (input instanceof ArrayBuffer) return Promise.resolve(input);
    if (ArrayBuffer.isView(input)) {
      return Promise.resolve(input.buffer.slice(input.byteOffset, input.byteOffset + input.byteLength));
    }
    if (input && typeof input.arrayBuffer === 'function') return input.arrayBuffer();
    return Promise.reject(new TypeError('Expected a JAR File, Blob, or buffer'));
  }

  function describeClass(entry, classFile) {
    return {
      path: entry.name,
      name: classFile.name,
      superName: classFile.superName,
      interfaces: classFile.interfaces,
      majorVersion: classFile.majorVersion,
      annotations: classFile.annotations.map(function (annotation) { return annotation.descriptor; }),
      constantPoolSize: classFile.constantPool.length - 1,
      fields: classFile.fields.map(function (field) {
        return {
          name: field.name,
          descriptor: field.descriptor,
          access: field.access,
          annotations: field.annotations.map(function (annotation) { return annotation.descriptor; })
        };
      }),
      methods: classFile.methods.map(function (method) {
        var instructions = [];
        if (method.code) {
          instructions = runtime.decodeBytecode(method.code.bytes);
          runtime.validateExceptionTable(method.code, instructions);
        }
        return {
          name: method.name,
          descriptor: method.descriptor,
          access: method.access,
          annotations: method.annotations.map(function (annotation) { return annotation.descriptor; }),
          hasCode: !!method.code,
          codeLength: method.code ? method.code.bytes.length : 0,
          instructionCount: instructions.length,
          instructionPreview: instructions.slice(0, 24).map(function (instruction) { return instruction.name; })
        };
      })
    };
  }

  /**
   * Parses every class file in a JAR. Archives are structurally validated and
   * each entry's CRC32 is checked before class parsing. Branch targets and
   * exception handlers are validated as part of decoding.
   */
  runtime.inspectJar = function (input) {
    return toArrayBuffer(input).then(function (buffer) {
      var zip = runtime.readZipDirectory(buffer);
      var classes = zip.entries.filter(function (entry) {
        return entry.name.slice(-6) === '.class';
      });
      if (classes.length > MAX_CLASS_FILES) {
        throw new Error('JAR class inspection is limited to ' + MAX_CLASS_FILES + ' class files');
      }
      var total = classes.reduce(function (sum, entry) { return sum + entry.size; }, 0);
      if (total > MAX_CLASS_TOTAL) throw new Error('Class files exceed the 32 MiB inspection limit');

      var results = [];
      var chain = Promise.resolve();
      classes.forEach(function (entry) {
        chain = chain.then(function () {
          return runtime.extractZipEntry(zip, entry).then(function (classBuffer) {
            var parsed;
            try {
              parsed = runtime.parseClassFile(classBuffer);
            } catch (error) {
              throw new Error(entry.name + ': ' + error.message);
            }
            results.push(describeClass(entry, parsed));
          });
        });
      });
      return chain.then(function () { return results; });
    });
  };
})();
