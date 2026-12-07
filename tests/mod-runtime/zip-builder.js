// Minimal deterministic ZIP writer used to build JAR fixtures for tests.
// Supports stored and deflated entries, custom CRC values (for corruption
// tests), and classic (non-ZIP64) archives.
const zlib = require('zlib');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(bytes) {
  let crc = 0xffffffff;
  for (let i = 0; i < bytes.length; i++) crc = CRC_TABLE[(crc ^ bytes[i]) & 0xff] ^ (crc >>> 8);
  return (crc ^ 0xffffffff) >>> 0;
}

function u16(value) {
  const b = Buffer.alloc(2);
  b.writeUInt16LE(value & 0xffff);
  return b;
}

function u32(value) {
  const b = Buffer.alloc(4);
  b.writeUInt32LE(value >>> 0);
  return b;
}

/**
 * entries: [{ name, data: Buffer|string, method: 0|8, crc?: number,
 *             compressed?: Buffer, uncompressedSize?: number,
 *             localName?: string, flags?: number }]
 */
function buildZip(entries) {
  const locals = [];
  const centrals = [];
  let offset = 0;

  for (const entry of entries) {
    const name = Buffer.from(entry.name, 'utf8');
    const data = Buffer.isBuffer(entry.data) ? entry.data : Buffer.from(entry.data || '');
    const method = entry.method === undefined ? 8 : entry.method;
    const stored = method === 0 ? data : zlib.deflateRawSync(data);
    const compressed = entry.compressed || stored;
    const crc = entry.crc === undefined ? crc32(data) : entry.crc;
    const size = entry.uncompressedSize === undefined ? data.length : entry.uncompressedSize;
    const localName = entry.localName ? Buffer.from(entry.localName, 'utf8') : name;
    const flags = entry.flags || 0;

    const local = Buffer.concat([
      u32(0x04034b50), u16(20), u16(flags), u16(method), u16(0), u16(0),
      u32(crc), u32(compressed.length), u32(size), u16(localName.length), u16(0),
      localName, compressed
    ]);
    const central = Buffer.concat([
      u32(0x02014b50), u16(20), u16(20), u16(flags), u16(method), u16(0), u16(0),
      u32(crc), u32(compressed.length), u32(size), u16(name.length), u16(0), u16(0),
      u16(0), u16(0), u32(0), u32(offset), name
    ]);
    locals.push(local);
    centrals.push(central);
    offset += local.length;
  }

  const centralDir = Buffer.concat(centrals);
  const eocd = Buffer.concat([
    u32(0x06054b50), u16(0), u16(0), u16(entries.length), u16(entries.length),
    u32(centralDir.length), u32(offset), u16(0)
  ]);
  return new Uint8Array(Buffer.concat([...locals, centralDir, eocd]));
}

module.exports = { buildZip, crc32 };
