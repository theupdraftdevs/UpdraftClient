(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_ARCHIVE_BYTES = 67108864;
  var MAX_ENTRY_BYTES = 16777216;

  var CRC_TABLE = (function () {
    var table = new Uint32Array(256);
    for (var n = 0; n < 256; n++) {
      var c = n;
      for (var k = 0; k < 8; k++) {
        c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
      }
      table[n] = c >>> 0;
    }
    return table;
  })();

  function asBytes(input) {
    if (input instanceof ArrayBuffer) return new Uint8Array(input);
    if (ArrayBuffer.isView(input)) {
      return new Uint8Array(input.buffer, input.byteOffset, input.byteLength);
    }
    throw new TypeError('Expected an ArrayBuffer or typed array');
  }

  function crc32Bytes(bytes, start, end) {
    var crc = 0xffffffff;
    for (var i = start; i < end; i++) {
      crc = CRC_TABLE[(crc ^ bytes[i]) & 0xff] ^ (crc >>> 8);
    }
    return (crc ^ 0xffffffff) >>> 0;
  }

  /** CRC32 of an ArrayBuffer or typed array, matching java.util.zip.CRC32. */
  runtime.crc32 = function (input) {
    var bytes = asBytes(input);
    return crc32Bytes(bytes, 0, bytes.length);
  };

  function decodeEntryName(bytes, start, length) {
    try {
      return new TextDecoder('utf-8', { fatal: true }).decode(bytes.subarray(start, start + length));
    } catch (error) {
      throw new Error('Invalid JAR: an entry name is not valid UTF-8');
    }
  }

  function isSafeEntryName(name) {
    if (name.length === 0 || name.charAt(0) === '/' || name.charAt(0) === '\\') return false;
    if (name.indexOf('\\') !== -1) return false;
    var parts = name.split('/');
    for (var i = 0; i < parts.length; i++) {
      if (parts[i] === '..') return false;
    }
    return true;
  }

  function readLocalHeader(bytes, view, entry) {
    if (entry.localOffset + 30 > bytes.length) {
      throw new Error('Invalid JAR: local header is out of bounds: ' + entry.name);
    }
    if (view.getUint32(entry.localOffset, true) !== 0x04034b50) {
      throw new Error('Invalid JAR: bad local header signature: ' + entry.name);
    }
    var localNameLength = view.getUint16(entry.localOffset + 26, true);
    var localExtraLength = view.getUint16(entry.localOffset + 28, true);
    var localNameStart = entry.localOffset + 30;
    var dataStart = localNameStart + localNameLength + localExtraLength;
    var dataEnd = dataStart + entry.compressedSize;
    if (dataStart < localNameStart || dataEnd > bytes.length || dataEnd < dataStart) {
      throw new Error('Invalid JAR: entry data is out of bounds: ' + entry.name);
    }
    var localName = decodeEntryName(bytes, localNameStart, localNameLength);
    if (localName !== entry.name) {
      throw new Error('Invalid JAR: local and central names differ for ' + entry.name);
    }
    entry.dataStart = dataStart;
    entry.dataEnd = dataEnd;
  }

  /**
   * Parses the central directory and local headers of a classic ZIP archive.
   * Returns the shared byte view plus fully validated entry metadata. ZIP64,
   * multi-disk archives, path traversal and local/central mismatches are
   * rejected before any entry is decompressed.
   */
  runtime.readZipDirectory = function (input) {
    var bytes = asBytes(input);
    if (bytes.length < 22) throw new Error('Invalid JAR: file is too small');
    if (bytes.length > MAX_ARCHIVE_BYTES) throw new Error('JAR exceeds the 64 MiB limit');
    var view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);

    var minimum = Math.max(0, bytes.length - 65557);
    var eocd = -1;
    for (var p = bytes.length - 22; p >= minimum; --p) {
      if (view.getUint32(p, true) === 0x06054b50) {
        var commentLength = view.getUint16(p + 20, true);
        if (p + 22 + commentLength === bytes.length) {
          eocd = p;
          break;
        }
      }
    }
    if (eocd < 0) throw new Error('Invalid JAR: ZIP end record not found');
    if (view.getUint16(eocd + 4, true) !== 0 || view.getUint16(eocd + 6, true) !== 0) {
      throw new Error('Multi-disk ZIP archives are not supported');
    }
    var entryCount = view.getUint16(eocd + 10, true);
    var centralSize = view.getUint32(eocd + 12, true);
    var centralOffset = view.getUint32(eocd + 16, true);
    if (entryCount === 0xffff || centralSize === 0xffffffff || centralOffset === 0xffffffff) {
      throw new Error('ZIP64 archives are not supported yet');
    }
    var centralEnd = centralOffset + centralSize;
    if (centralEnd > eocd || centralEnd > bytes.length || centralEnd < centralOffset) {
      throw new Error('Invalid JAR: central directory is out of bounds');
    }

    var cursor = centralOffset;
    var entries = [];
    for (var i = 0; i < entryCount; ++i) {
      if (cursor + 46 > centralEnd) throw new Error('Invalid JAR: malformed central directory');
      if (view.getUint32(cursor, true) !== 0x02014b50) {
        throw new Error('Invalid JAR: bad central directory signature at ' + cursor);
      }
      var flags = view.getUint16(cursor + 8, true);
      var method = view.getUint16(cursor + 10, true);
      var crc = view.getUint32(cursor + 16, true);
      var compressedSize = view.getUint32(cursor + 20, true);
      var size = view.getUint32(cursor + 24, true);
      var nameLength = view.getUint16(cursor + 28, true);
      var extraLength = view.getUint16(cursor + 30, true);
      var entryCommentLength = view.getUint16(cursor + 32, true);
      var localOffset = view.getUint32(cursor + 42, true);
      var recordEnd = cursor + 46 + nameLength + extraLength + entryCommentLength;
      if (recordEnd > centralEnd) {
        throw new Error('Invalid JAR: central directory entry is truncated');
      }
      var name = decodeEntryName(bytes, cursor + 46, nameLength);
      if (!isSafeEntryName(name)) {
        throw new Error('Invalid JAR: unsafe entry path: ' + name);
      }
      if (size > MAX_ENTRY_BYTES) {
        throw new Error('JAR entry exceeds the 16 MiB limit: ' + name);
      }
      var entry = {
        name: name,
        flags: flags,
        method: method,
        crc32: crc,
        compressedSize: compressedSize,
        size: size,
        localOffset: localOffset,
        dataStart: -1,
        dataEnd: -1
      };
      // Directory records and names with a trailing slash carry no payload.
      if (name.charAt(name.length - 1) !== '/') {
        readLocalHeader(bytes, view, entry);
      }
      entries.push(entry);
      cursor = recordEnd;
    }
    if (cursor !== centralEnd) {
      throw new Error('Invalid JAR: central directory size does not match its entries');
    }
    return { bytes: bytes, view: view, entries: entries, eocd: eocd };
  };

  /**
   * Extracts and verifies one entry. Supports stored and deflate entries and
   * checks the uncompressed size plus the CRC32 recorded in the central
   * directory, so truncated or modified archives are detected.
   */
  runtime.extractZipEntry = function (zip, entry) {
    if (!zip || !entry) throw new TypeError('Expected a ZIP directory and entry');
    if ((entry.flags & 1) !== 0) {
      return Promise.reject(new Error('Encrypted JAR entries are not supported: ' + entry.name));
    }
    if (entry.dataStart < 0 || entry.dataEnd < entry.dataStart) {
      return Promise.reject(new Error('Invalid JAR: entry was not located: ' + entry.name));
    }
    var bytes = zip.bytes;
    var compressed = bytes.subarray(entry.dataStart, entry.dataEnd);
    var contentPromise;
    if (entry.method === 0) {
      if (entry.compressedSize !== entry.size) {
        return Promise.reject(new Error('Invalid stored entry size: ' + entry.name));
      }
      contentPromise = Promise.resolve(compressed.slice());
    } else if (entry.method === 8) {
      if (typeof DecompressionStream === 'undefined') {
        return Promise.reject(new Error('This browser does not support ZIP deflate decompression'));
      }
      var stream;
      try {
        stream = new Blob([compressed]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
      } catch (error) {
        return Promise.reject(new Error('Could not start ZIP decompression: ' + error.message));
      }
      contentPromise = new Response(stream).arrayBuffer().then(function (result) {
        return new Uint8Array(result);
      });
    } else {
      return Promise.reject(new Error('Unsupported ZIP compression method ' + entry.method + ': ' + entry.name));
    }
    return contentPromise.then(function (uncompressed) {
      if (uncompressed.length !== entry.size) {
        throw new Error('JAR entry size does not match its ZIP directory record: ' + entry.name);
      }
      var actual = crc32Bytes(uncompressed, 0, uncompressed.length);
      if (actual !== entry.crc32) {
        throw new Error('JAR entry CRC32 mismatch: ' + entry.name);
      }
      return uncompressed.buffer.slice(
        uncompressed.byteOffset,
        uncompressed.byteOffset + uncompressed.byteLength
      );
    });
  };
})();
