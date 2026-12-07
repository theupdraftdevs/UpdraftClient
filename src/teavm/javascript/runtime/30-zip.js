(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_METADATA_BYTES = 1048576;

  function toArrayBuffer(input) {
    if (input && typeof input.arrayBuffer === 'function') {
      if (typeof input.size === 'number' && input.size > 67108864) {
        return Promise.reject(new Error('JAR exceeds the 64 MiB limit'));
      }
      return input.arrayBuffer();
    }
    if (input instanceof ArrayBuffer) return Promise.resolve(input);
    if (ArrayBuffer.isView(input)) {
      return Promise.resolve(input.buffer.slice(input.byteOffset, input.byteOffset + input.byteLength));
    }
    return Promise.reject(new TypeError('Expected a File, Blob, ArrayBuffer, or typed array'));
  }

  /**
   * Reads fabric.mod.json from a JAR after validating the archive structure,
   * sizes and CRC32. Only the metadata entry is decompressed.
   */
  runtime.parseJar = function (input) {
    return toArrayBuffer(input).then(function (buffer) {
      var zip = runtime.readZipDirectory(buffer);
      var matches = zip.entries.filter(function (entry) {
        return entry.name === 'fabric.mod.json';
      });
      if (matches.length === 0) throw new Error('JAR does not contain a root fabric.mod.json');
      if (matches.length > 1) throw new Error('JAR contains more than one fabric.mod.json');
      var entry = matches[0];
      if (entry.size > MAX_METADATA_BYTES) throw new Error('fabric.mod.json exceeds the 1 MiB limit');
      return runtime.extractZipEntry(zip, entry).then(function (metadataBuffer) {
        if (metadataBuffer.byteLength > MAX_METADATA_BYTES) {
          throw new Error('fabric.mod.json exceeds the 1 MiB limit');
        }
        var source;
        try {
          source = new TextDecoder('utf-8', { fatal: true }).decode(metadataBuffer);
        } catch (error) {
          throw new Error('fabric.mod.json is not valid UTF-8');
        }
        return runtime.parseMetadata(source);
      });
    });
  };
})();
