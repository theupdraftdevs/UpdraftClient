package net.lax1dude.eaglercraft.internal;

import org.teavm.jso.JSBody;

/**
 * Small JavaScript-target hook bridge for the browser mod-runtime prototype.
 *
 * This is deliberately a narrow event hook, not a general bytecode or Mixin
 * implementation. The JavaScript target installs the browser API; other
 * runtimes provide no-op implementations so shared game sources still compile.
 */
public final class ModRuntimeHooks {

    private ModRuntimeHooks() {
    }

    public static void initialize() {
        ensureRuntime0();
    }

    /**
     * Dispatches a cancellable event. Returning false from a listener prevents
     * the hooked game operation from running.
     */
    public static boolean allow(String eventName) {
        ensureRuntime0();
        return dispatch0(eventName);
    }

    /**
     * Dispatches the jump event with a read-only snapshot of the entity state.
     * The snapshot avoids exposing TeaVM's internal Java object representation.
     */
    public static boolean allowLivingEntityJump(int entityId, double x, double y, double z, float yaw, boolean sprinting) {
        ensureRuntime0();
        return dispatchLivingEntityJump0(entityId, x, y, z, yaw, sprinting);
    }

    @JSBody(params = {}, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "if (root.updraftModRuntime) return;" +
            "var listeners = Object.create(null);" +
            "var runtime = {};" +
            "runtime.on = function(name, callback) {" +
            "  if (typeof callback !== 'function') throw new TypeError('Hook callback must be a function');" +
            "  var list = listeners[name] || (listeners[name] = []);" +
            "  list.push(callback);" +
            "  var active = true;" +
            "  return function() {" +
            "    if (!active) return;" +
            "    active = false;" +
            "    var current = listeners[name];" +
            "    if (!current) return;" +
            "    var index = current.indexOf(callback);" +
            "    if (index !== -1) current.splice(index, 1);" +
            "    if (current.length === 0) delete listeners[name];" +
            "  };" +
            "};" +
            "runtime.off = function(name, callback) {" +
            "  var list = listeners[name];" +
            "  if (!list) return false;" +
            "  var index = list.indexOf(callback);" +
            "  if (index === -1) return false;" +
            "  list.splice(index, 1);" +
            "  if (list.length === 0) delete listeners[name];" +
            "  return true;" +
            "};" +
            "runtime.listenerCount = function(name) {" +
            "  var list = listeners[name];" +
            "  return list ? list.length : 0;" +
            "};" +
            "runtime.parseMetadata = function(source) {" +
            "  if (typeof source !== 'string') throw new TypeError('Mod metadata must be a JSON string');" +
            "  if (source.length > 1048576) throw new Error('Mod metadata exceeds the 1 MiB limit');" +
            "  var data;" +
            "  try { data = JSON.parse(source); } catch (error) {" +
            "    throw new Error('Invalid fabric.mod.json: ' + error.message);" +
            "  }" +
            "  if (!data || typeof data !== 'object' || Array.isArray(data)) {" +
            "    throw new Error('Mod metadata must contain a JSON object');" +
            "  }" +
            "  function stringField(object, key, required, maxLength) {" +
            "    var value = object[key];" +
            "    if (value === undefined || value === null) {" +
            "      if (required) throw new Error('Missing required metadata field: ' + key);" +
            "      return undefined;" +
            "    }" +
            "    if (typeof value !== 'string' || (required && value.length === 0) || value.length > maxLength) {" +
            "      throw new Error('Invalid metadata field: ' + key);" +
            "    }" +
            "    return value;" +
            "  }" +
            "  if (data.schemaVersion !== undefined && data.schemaVersion !== 1) {" +
            "    throw new Error('Only Fabric metadata schemaVersion 1 is supported');" +
            "  }" +
            "  var id = stringField(data, 'id', true, 64);" +
            "  if (!/^[a-z][a-z0-9_-]{0,63}$/.test(id)) throw new Error('Invalid mod id: ' + id);" +
            "  var version = stringField(data, 'version', true, 256);" +
            "  var name = stringField(data, 'name', false, 256);" +
            "  var description = stringField(data, 'description', false, 8192);" +
            "  var environment = stringField(data, 'environment', false, 16);" +
            "  if (environment !== undefined && environment !== '*' && environment !== 'client' && environment !== 'server') {" +
            "    throw new Error('Invalid mod environment: ' + environment);" +
            "  }" +
            "  var result = { schemaVersion: 1, id: id, version: version, name: name || id," +
            "    description: description || '', environment: environment || '*' };" +
            "  if (data.authors !== undefined) {" +
            "    if (!Array.isArray(data.authors)) throw new Error('authors must be an array');" +
            "    result.authors = data.authors.map(function(author) {" +
            "      if (typeof author === 'string') return author;" +
            "      if (!author || typeof author !== 'object' || Array.isArray(author) || typeof author.name !== 'string') {" +
            "        throw new Error('Each author must be a string or an object with a name');" +
            "      }" +
            "      var copy = { name: author.name };" +
            "      if (author.contact !== undefined) {" +
            "        if (!author.contact || typeof author.contact !== 'object' || Array.isArray(author.contact)) {" +
            "          throw new Error('Author contact must be an object');" +
            "        }" +
            "        var contactCopy = {};Object.keys(author.contact).forEach(function(contactKey) { contactCopy[contactKey] = author.contact[contactKey]; });copy.contact = Object.freeze(contactCopy);" +
            "      }" +
            "      return Object.freeze(copy);" +
            "    });" +
            "    Object.freeze(result.authors);" +
            "  }" +
            "  ['depends', 'recommends', 'suggests', 'conflicts', 'breaks'].forEach(function(key) {" +
            "    if (data[key] === undefined) return;" +
            "    var values = data[key];" +
            "    if (!values || typeof values !== 'object' || Array.isArray(values)) throw new Error(key + ' must be an object');" +
            "    var copy = {};" +
            "    Object.keys(values).forEach(function(dep) {" +
            "      var value = values[dep];" +
            "      if (typeof value === 'string') copy[dep] = value;" +
            "      else if (Array.isArray(value) && value.every(function(item) { return typeof item === 'string'; })) {" +
            "        copy[dep] = Object.freeze(value.slice());" +
            "      } else throw new Error('Invalid dependency declaration: ' + dep);" +
            "    });" +
            "    result[key] = Object.freeze(copy);" +
            "  });" +
            "  if (data.entrypoints !== undefined) {" +
            "    var entries = data.entrypoints;" +
            "    if (!entries || typeof entries !== 'object' || Array.isArray(entries)) throw new Error('entrypoints must be an object');" +
            "    var entryCopy = {};" +
            "    Object.keys(entries).forEach(function(key) {" +
            "      if (!Array.isArray(entries[key])) throw new Error('Entrypoint ' + key + ' must be an array');" +
            "      entryCopy[key] = Object.freeze(entries[key].map(function(entry) {" +
            "        if (typeof entry === 'string') return entry;" +
            "        if (!entry || typeof entry !== 'object' || Array.isArray(entry) || typeof entry.value !== 'string') {" +
            "          throw new Error('Invalid entrypoint in ' + key);" +
            "        }" +
            "        var item = { value: entry.value };" +
            "        if (entry.adapter !== undefined) {" +
            "          if (typeof entry.adapter !== 'string') throw new Error('Entrypoint adapter must be a string');" +
            "          item.adapter = entry.adapter;" +
            "        }" +
            "        return Object.freeze(item);" +
            "      }));" +
            "    });" +
            "    result.entrypoints = Object.freeze(entryCopy);" +
            "  }" +
            "  return Object.freeze(result);" +
            "};" +
            "runtime.parseJar = function(input) {" +
            "  var readPromise;" +
            "  if (input && typeof input.arrayBuffer === 'function') {" +
            "    if (typeof input.size === 'number' && input.size > 67108864) return Promise.reject(new Error('JAR exceeds the 64 MiB limit'));" +
            "    readPromise = input.arrayBuffer();" +
            "  } else if (input instanceof ArrayBuffer) {" +
            "    readPromise = Promise.resolve(input);" +
            "  } else if (ArrayBuffer.isView(input)) {" +
            "    readPromise = Promise.resolve(input.buffer.slice(input.byteOffset, input.byteOffset + input.byteLength));" +
            "  } else {" +
            "    return Promise.reject(new TypeError('Expected a File, Blob, ArrayBuffer, or typed array'));" +
            "  }" +
            "  return readPromise.then(function(buffer) {" +
            "    if (buffer.byteLength > 67108864) throw new Error('JAR exceeds the 64 MiB limit');" +
            "    var bytes = new Uint8Array(buffer);" +
            "    var view = new DataView(buffer);" +
            "    var minimum = Math.max(0, bytes.length - 65557);" +
            "    var end = -1;" +
            "    for (var p = bytes.length - 22; p >= minimum; --p) {" +
            "      if (view.getUint32(p, true) === 0x06054b50) { end = p; break; }" +
            "    }" +
            "    if (end < 0) throw new Error('Invalid JAR: ZIP end record not found');" +
            "    if (view.getUint16(end + 4, true) !== 0 || view.getUint16(end + 6, true) !== 0) throw new Error('Multi-disk ZIP archives are not supported');" +
            "    var entries = view.getUint16(end + 10, true);" +
            "    var centralSize = view.getUint32(end + 12, true);" +
            "    var centralOffset = view.getUint32(end + 16, true);" +
            "    if (entries === 0xffff || centralSize === 0xffffffff || centralOffset === 0xffffffff) throw new Error('ZIP64 archives are not supported yet');" +
            "    if (centralOffset + centralSize > end || centralOffset + centralSize > bytes.length) throw new Error('Invalid JAR: central directory is out of bounds');" +
            "    var cursor = centralOffset;" +
            "    var found = null;" +
            "    for (var i = 0; i < entries; ++i) {" +
            "      if (cursor + 46 > bytes.length || view.getUint32(cursor, true) !== 0x02014b50) throw new Error('Invalid JAR: malformed central directory');" +
            "      var flags = view.getUint16(cursor + 8, true);" +
            "      var method = view.getUint16(cursor + 10, true);" +
            "      var compressedSize = view.getUint32(cursor + 20, true);" +
            "      var uncompressedSize = view.getUint32(cursor + 24, true);" +
            "      var nameLength = view.getUint16(cursor + 28, true);" +
            "      var extraLength = view.getUint16(cursor + 30, true);" +
            "      var commentLength = view.getUint16(cursor + 32, true);" +
            "      var localOffset = view.getUint32(cursor + 42, true);" +
            "      var recordEnd = cursor + 46 + nameLength + extraLength + commentLength;" +
            "      if (recordEnd > bytes.length) throw new Error('Invalid JAR: central directory entry is truncated');" +
            "      var filename = new TextDecoder('utf-8').decode(bytes.subarray(cursor + 46, cursor + 46 + nameLength));" +
            "      if (filename === 'fabric.mod.json') {" +
            "        if (found) throw new Error('JAR contains more than one fabric.mod.json');" +
            "        found = { flags: flags, method: method, compressedSize: compressedSize," +
            "          uncompressedSize: uncompressedSize, localOffset: localOffset };" +
            "      }" +
            "      cursor = recordEnd;" +
            "    }" +
            "    if (!found) throw new Error('JAR does not contain a root fabric.mod.json');" +
            "    if ((found.flags & 1) !== 0) throw new Error('Encrypted JAR entries are not supported');" +
            "    if (found.uncompressedSize > 1048576) throw new Error('fabric.mod.json exceeds the 1 MiB limit');" +
            "    if (found.localOffset + 30 > bytes.length || view.getUint32(found.localOffset, true) !== 0x04034b50) throw new Error('Invalid JAR: local file header is missing');" +
            "    var localNameLength = view.getUint16(found.localOffset + 26, true);" +
            "    var localExtraLength = view.getUint16(found.localOffset + 28, true);" +
            "    var dataStart = found.localOffset + 30 + localNameLength + localExtraLength;" +
            "    var dataEnd = dataStart + found.compressedSize;" +
            "    if (dataEnd > bytes.length || dataStart < found.localOffset) throw new Error('Invalid JAR: metadata entry is out of bounds');" +
            "    var compressed = bytes.subarray(dataStart, dataEnd);" +
            "    var contentPromise;" +
            "    if (found.method === 0) {" +
            "      contentPromise = Promise.resolve(compressed.slice().buffer);" +
            "    } else if (found.method === 8) {" +
            "      if (typeof DecompressionStream === 'undefined') throw new Error('This browser does not support ZIP deflate decompression');" +
            "      var stream;" +
            "      try { stream = new Blob([compressed]).stream().pipeThrough(new DecompressionStream('deflate-raw')); }" +
            "      catch (error) { throw new Error('Could not start ZIP decompression: ' + error.message); }" +
            "      contentPromise = new Response(stream).arrayBuffer();" +
            "    } else {" +
            "      throw new Error('Unsupported ZIP compression method: ' + found.method);" +
            "    }" +
            "    return contentPromise.then(function(metadataBuffer) {" +
            "      if (metadataBuffer.byteLength !== found.uncompressedSize) throw new Error('JAR metadata size does not match its ZIP directory entry');" +
            "      if (metadataBuffer.byteLength > 1048576) throw new Error('fabric.mod.json exceeds the 1 MiB limit');" +
            "      var source;" +
            "      try { source = new TextDecoder('utf-8', { fatal: true }).decode(metadataBuffer); }" +
            "      catch (error) { throw new Error('fabric.mod.json is not valid UTF-8'); }" +
            "      return runtime.parseMetadata(source);" +
            "    });" +
            "  });" +
            "};" +
            "function openModDatabase() {" +
            "  return new Promise(function(resolve, reject) {" +
            "    if (!root.indexedDB) { reject(new Error(\"This browser does not support persistent mod storage\")); return; }" +
            "    var request = root.indexedDB.open(\"updraft-client-mods\", 1);" +
            "    request.onupgradeneeded = function() {" +
            "      var db = request.result;" +
            "      if (!db.objectStoreNames.contains(\"mods\")) db.createObjectStore(\"mods\", { keyPath: \"id\" });" +
            "    };" +
            "    request.onsuccess = function() { resolve(request.result); };" +
            "    request.onerror = function() { reject(request.error || new Error(\"Could not open mod storage\")); };" +
            "  });" +
            "}" +
            "runtime.installJar = function(file) {" +
            "  if (!file || typeof file.arrayBuffer !== \"function\") return Promise.reject(new TypeError(\"Choose a JAR file\"));" +
            "  if (file.size > 67108864) return Promise.reject(new Error(\"JAR exceeds the 64 MiB limit\"));" +
            "  return file.arrayBuffer().then(function(bytes) {" +
            "    return runtime.parseJar(bytes).then(function(metadata) {" +
            "      return openModDatabase().then(function(db) {" +
            "        return new Promise(function(resolve, reject) {" +
            "          var tx = db.transaction(\"mods\", \"readwrite\");" +
            "          tx.objectStore(\"mods\").add({" +
            "            id: metadata.id, metadata: metadata, bytes: bytes," +
            "            fileName: file.name || metadata.id + \".jar\", installedAt: Date.now()" +
            "          });" +
            "          tx.oncomplete = function() { db.close(); resolve(metadata); };" +
            "          tx.onerror = function() { db.close(); reject(tx.error || new Error(\"Could not install mod\")); };" +
            "          tx.onabort = function() { db.close(); reject(tx.error || new Error(\"Mod installation was cancelled\")); };" +
            "        });" +
            "      });" +
            "    });" +
            "  });" +
            "};" +
            "runtime.listMods = function() {" +
            "  return openModDatabase().then(function(db) {" +
            "    return new Promise(function(resolve, reject) {" +
            "      var tx = db.transaction(\"mods\", \"readonly\");" +
            "      var request = tx.objectStore(\"mods\").getAll();" +
            "      request.onsuccess = function() {" +
            "        var records = request.result || [];" +
            "        records.sort(function(a, b) { return String(a.metadata.name).localeCompare(String(b.metadata.name)); });" +
            "        resolve(records.map(function(record) { return record.metadata; }));" +
            "      };" +
            "      request.onerror = function() { reject(request.error || new Error(\"Could not read installed mods\")); };" +
            "      tx.oncomplete = function() { db.close(); };" +
            "      tx.onerror = function() { db.close(); reject(tx.error || new Error(\"Could not read installed mods\")); };" +
            "    });" +
            "  });" +
            "};" +
            "runtime.removeMod = function(id) {" +
            "  return openModDatabase().then(function(db) {" +
            "    return new Promise(function(resolve, reject) {" +
            "      var tx = db.transaction(\"mods\", \"readwrite\");" +
            "      tx.objectStore(\"mods\").delete(id);" +
            "      tx.oncomplete = function() { db.close(); resolve(true); };" +
            "      tx.onerror = function() { db.close(); reject(tx.error || new Error(\"Could not remove mod\")); };" +
            "      tx.onabort = function() { db.close(); reject(tx.error || new Error(\"Could not remove mod\")); };" +
            "    });" +
            "  });" +
            "};" +
            "runtime.getJar = function(id) {" +
            "  return openModDatabase().then(function(db) {" +
            "    return new Promise(function(resolve, reject) {" +
            "      var tx = db.transaction(\"mods\", \"readonly\");" +
            "      var request = tx.objectStore(\"mods\").get(id);" +
            "      request.onsuccess = function() { resolve(request.result ? request.result.bytes : null); };" +
            "      request.onerror = function() { reject(request.error || new Error(\"Could not read stored JAR\")); };" +
            "      tx.oncomplete = function() { db.close(); };" +
            "      tx.onerror = function() { db.close(); reject(tx.error || new Error(\"Could not read stored JAR\")); };" +
            "    });" +
            "  });" +
            "};" +
            "runtime.openModMenu = function() {" +
            "  var doc = root.document;" +
            "  if (!doc || !doc.body) throw new Error(\"The browser mod menu requires a document\");" +
            "  if (doc.getElementById(\"updraft-mod-menu-overlay\")) return;" +
            "  var style = doc.createElement(\"style\");" +
            "  style.id = \"updraft-mod-menu-style\";" +
            "  style.textContent = \"#updraft-mod-menu-overlay{position:fixed;inset:0;z-index:2147483000;background:rgba(4,9,15,.86);display:flex;align-items:center;justify-content:center;padding:18px;box-sizing:border-box;font-family:Arial,sans-serif;color:#e8f1f5}#updraft-mod-menu{width:min(760px,96vw);max-height:88vh;overflow:auto;background:#101923;border:1px solid #315064;border-radius:12px;box-shadow:0 20px 70px #000b;padding:22px;box-sizing:border-box}#updraft-mod-menu .up-header{display:flex;align-items:center;justify-content:space-between;gap:12px;border-bottom:1px solid #293d4b;padding-bottom:14px}#updraft-mod-menu h2{margin:0;color:#8ce6d2;font-size:22px;letter-spacing:1px}#updraft-mod-menu .up-sub{color:#9aafbd;font-size:13px;margin-top:5px}#updraft-mod-menu button{border:1px solid #426174;background:#1b2b38;color:#e8f1f5;border-radius:6px;padding:9px 13px;cursor:pointer;font-weight:600}#updraft-mod-menu button:hover{background:#284355;border-color:#70d6c4}#updraft-mod-menu button:disabled{opacity:.5;cursor:wait}#updraft-mod-menu .up-primary{background:#176b65;border-color:#36a99a}#updraft-mod-menu .up-list{display:flex;flex-direction:column;gap:9px;margin:18px 0}#updraft-mod-menu .up-card{display:flex;align-items:center;justify-content:space-between;gap:14px;padding:13px;background:#172430;border:1px solid #293d4b;border-radius:8px}#updraft-mod-menu .up-name{font-weight:700;font-size:15px;color:#f3f7f9}#updraft-mod-menu .up-meta{font-size:12px;color:#91a8b7;margin-top:4px;overflow-wrap:anywhere}#updraft-mod-menu .up-state{font-size:11px;color:#e0b36b;margin-top:5px}#updraft-mod-menu .up-empty{padding:35px 12px;text-align:center;color:#9aafbd;border:1px dashed #365064;border-radius:8px}#updraft-mod-menu .up-footer{display:flex;align-items:center;justify-content:space-between;gap:12px;border-top:1px solid #293d4b;padding-top:14px}#updraft-mod-menu .up-status{font-size:12px;color:#9aafbd;overflow-wrap:anywhere}#updraft-mod-menu .up-close{font-size:20px;padding:4px 10px}\";" +
            "  doc.head.appendChild(style);" +
            "  var overlay = doc.createElement(\"div\");" +
            "  overlay.id = \"updraft-mod-menu-overlay\";" +
            "  var panel = doc.createElement(\"section\");" +
            "  panel.id = \"updraft-mod-menu\";" +
            "  panel.setAttribute(\"role\", \"dialog\");" +
            "  panel.setAttribute(\"aria-modal\", \"true\");" +
            "  panel.setAttribute(\"aria-label\", \"Updraft mod manager\");" +
            "  var header = doc.createElement(\"div\");" +
            "  header.className = \"up-header\";" +
            "  var heading = doc.createElement(\"div\");" +
            "  var title = doc.createElement(\"h2\");" +
            "  title.textContent = \"UPDRAFT MODS\";" +
            "  var subtitle = doc.createElement(\"div\");" +
            "  subtitle.className = \"up-sub\";" +
            "  subtitle.textContent = \"Your installed browser mods\";" +
            "  heading.appendChild(title);" +
            "  heading.appendChild(subtitle);" +
            "  var close = doc.createElement(\"button\");" +
            "  close.className = \"up-close\";" +
            "  close.type = \"button\";" +
            "  close.textContent = \"×\";" +
            "  close.setAttribute(\"aria-label\", \"Close mod manager\");" +
            "  header.appendChild(heading);" +
            "  header.appendChild(close);" +
            "  panel.appendChild(header);" +
            "  var list = doc.createElement(\"div\");" +
            "  list.className = \"up-list\";" +
            "  panel.appendChild(list);" +
            "  var footer = doc.createElement(\"div\");" +
            "  footer.className = \"up-footer\";" +
            "  var status = doc.createElement(\"div\");" +
            "  status.className = \"up-status\";" +
            "  status.textContent = \"Mods are stored in this browser. Loading mod code is not supported yet.\";" +
            "  var actions = doc.createElement(\"div\");" +
            "  var upload = doc.createElement(\"button\");" +
            "  upload.className = \"up-primary\";" +
            "  upload.type = \"button\";" +
            "  upload.textContent = \"Install JAR\";" +
            "  var done = doc.createElement(\"button\");" +
            "  done.type = \"button\";" +
            "  done.textContent = \"Close\";" +
            "  actions.appendChild(upload);" +
            "  actions.appendChild(done);" +
            "  footer.appendChild(status);" +
            "  footer.appendChild(actions);" +
            "  panel.appendChild(footer);" +
            "  var input = doc.createElement(\"input\");" +
            "  input.type = \"file\";" +
            "  input.accept = \".jar,application/java-archive\";" +
            "  input.multiple = true;" +
            "  input.style.display = \"none\";" +
            "  panel.appendChild(input);" +
            "  overlay.appendChild(panel);" +
            "  doc.body.appendChild(overlay);" +
            "  function closeMenu() {" +
            "    if (overlay.parentNode) overlay.parentNode.removeChild(overlay);" +
            "    if (style.parentNode) style.parentNode.removeChild(style);" +
            "  }" +
            "  close.addEventListener(\"click\", closeMenu);" +
            "  done.addEventListener(\"click\", closeMenu);" +
            "  overlay.addEventListener(\"click\", function(event) { if (event.target === overlay) closeMenu(); });" +
            "  upload.addEventListener(\"click\", function() { input.click(); });" +
            "  function addText(parent, className, value) {" +
            "    var node = doc.createElement(\"div\");" +
            "    node.className = className;" +
            "    node.textContent = value;" +
            "    parent.appendChild(node);" +
            "    return node;" +
            "  }" +
            "  function refresh() {" +
            "    list.textContent = \"\";" +
            "    runtime.listMods().then(function(mods) {" +
            "      if (!mods.length) {" +
            "        addText(list, \"up-empty\", \"No mods installed yet. Choose a Fabric-compatible JAR to get started.\");" +
            "        return;" +
            "      }" +
            "      mods.forEach(function(mod) {" +
            "        var card = doc.createElement(\"div\");" +
            "        card.className = \"up-card\";" +
            "        var info = doc.createElement(\"div\");" +
            "        info.style.minWidth = \"0\";" +
            "        addText(info, \"up-name\", (mod.name || mod.id) + \"  ·  \" + mod.version);" +
            "        addText(info, \"up-meta\", mod.id + (mod.authors && mod.authors.length ? \"  ·  \" + mod.authors.map(function(author) { return typeof author === \"string\" ? author : author.name; }).join(\", \") : \"\"));" +
            "        addText(info, \"up-state\", \"STORED LOCALLY  ·  NOT LOADED\");" +
            "        var inspect = doc.createElement(\"button\");" +
            "        inspect.type = \"button\";" +
            "        inspect.textContent = \"Inspect classes\";" +
            "        inspect.addEventListener(\"click\", function() {" +
            "          inspect.disabled = true; inspect.textContent = \"Inspecting…\";" +
            "          runtime.getJar(mod.id).then(function(bytes) {" +
            "            if (!bytes) throw new Error(\"Stored JAR data is missing\");" +
            "            return runtime.inspectJar(bytes);" +
            "          }).then(function(classes) {" +
            "            var details = doc.createElement(\"div\"); details.className = \"up-meta\";" +
            "            var mixinAnnotations = 0;" +
            "            classes.forEach(function(item) { item.methods.forEach(function(method) { mixinAnnotations += method.annotations.filter(function(annotation) { return /\\/(Mixin|Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyConstant|Overwrite);$/.test(annotation); }).length; }); });" +
            "            details.textContent = classes.length + \" class file(s), \" + mixinAnnotations + \" Mixin annotation(s): \" + classes.slice(0, 8).map(function(item) { return item.name + \" (\" + item.methods.length + \" methods)\"; }).join(\" · \") + (classes.length > 8 ? \" · …\" : \"\");" +
            "            info.appendChild(details); inspect.textContent = \"Inspected\";" +
            "            status.textContent = \"Parsed class-file structures only. No mod code was executed.\";" +
            "          }).catch(function(error) { status.textContent = error.message; inspect.textContent = \"Retry inspect\"; inspect.disabled = false; });" +
            "        });" +
            "        var remove = doc.createElement(\"button\");" +
            "        remove.type = \"button\";" +
            "        remove.textContent = \"Remove\";" +
            "        remove.addEventListener(\"click\", function() {" +
            "          if (!root.confirm || root.confirm(\"Remove \" + (mod.name || mod.id) + \" from this browser?\")) {" +
            "            remove.disabled = true;" +
            "            runtime.removeMod(mod.id).then(function() {" +
            "              status.textContent = \"Removed \" + mod.id;" +
            "              refresh();" +
            "            }, function(error) {" +
            "              status.textContent = error.message;" +
            "              remove.disabled = false;" +
            "            });" +
            "          }" +
            "        });" +
            "        var controls = doc.createElement(\"div\"); controls.style.display = \"flex\"; controls.style.gap = \"7px\";" +
            "        controls.appendChild(inspect); controls.appendChild(remove);" +
            "        card.appendChild(info);" +
            "        card.appendChild(controls);" +
            "        list.appendChild(card);" +
            "      });" +
            "    }).catch(function(error) { addText(list, \"up-empty\", error.message); });" +
            "  }" +
            "  input.addEventListener(\"change\", function() {" +
            "    var files = Array.prototype.slice.call(input.files || []);" +
            "    if (!files.length) return;" +
            "    upload.disabled = true;" +
            "    status.textContent = \"Installing \" + files.length + \" JAR file(s)…\";" +
            "    var chain = Promise.resolve();" +
            "    files.forEach(function(file) {" +
            "      chain = chain.then(function() {" +
            "        return runtime.installJar(file).then(function(mod) {" +
            "          status.textContent = \"Installed metadata for \" + mod.id;" +
            "        }, function(error) {" +
            "          status.textContent = file.name + \": \" + error.message;" +
            "        });" +
            "      });" +
            "    });" +
            "    chain.then(function() {" +
            "      upload.disabled = false;" +
            "      input.value = \"\";" +
            "      refresh();" +
            "    });" +
            "  });" +
            "  refresh();" +
            "};" +
            "runtime.parseClassFile = function(input) {" +
            "  var bytes;" +
            "  if (input instanceof ArrayBuffer) bytes = new Uint8Array(input);" +
            "  else if (ArrayBuffer.isView(input)) bytes = new Uint8Array(input.buffer, input.byteOffset, input.byteLength);" +
            "  else throw new TypeError(\"Expected an ArrayBuffer or typed array\");" +
            "  if (bytes.length < 10 || bytes.length > 16777216) throw new Error(\"Invalid class file size\");" +
            "  var view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);" +
            "  var offset = 0;" +
            "  function need(count) {" +
            "    if (count < 0 || offset + count > bytes.length) throw new Error(\"Truncated class file at byte \" + offset);" +
            "  }" +
            "  function u1() { need(1); return view.getUint8(offset++); }" +
            "  function u2() { need(2); var value = view.getUint16(offset, false); offset += 2; return value; }" +
            "  function u4() { need(4); var value = view.getUint32(offset, false); offset += 4; return value; }" +
            "  function skip(count) { need(count); offset += count; }" +
            "  if (u4() !== 0xCAFEBABE) throw new Error(\"Invalid class file magic\");" +
            "  var minorVersion = u2();" +
            "  var majorVersion = u2();" +
            "  var cpCount = u2();" +
            "  if (cpCount < 1 || cpCount > 65535) throw new Error(\"Invalid constant pool size\");" +
            "  var cp = new Array(cpCount);" +
            "  for (var i = 1; i < cpCount; ++i) {" +
            "    var tag = u1();" +
            "    var entry;" +
            "    switch (tag) {" +
            "      case 1: {" +
            "        var length = u2();" +
            "        need(length);" +
            "        var slice = bytes.subarray(offset, offset + length);" +
            "        offset += length;" +
            "        entry = { tag: tag, value: new TextDecoder(\"utf-8\").decode(slice) };" +
            "        break;" +
            "      }" +
            "      case 3: case 4:" +
            "        entry = { tag: tag, value: u4() };" +
            "        break;" +
            "      case 5: case 6:" +
            "        need(8);" +
            "        entry = { tag: tag, high: u4(), low: u4() };" +
            "        cp[i] = entry;" +
            "        ++i;" +
            "        continue;" +
            "      case 7: case 8: case 16: case 19: case 20:" +
            "        entry = { tag: tag, index: u2() };" +
            "        break;" +
            "      case 9: case 10: case 11: case 12: case 17: case 18:" +
            "        entry = { tag: tag, first: u2(), second: u2() };" +
            "        break;" +
            "      case 15:" +
            "        entry = { tag: tag, kind: u1(), index: u2() };" +
            "        break;" +
            "      default:" +
            "        throw new Error(\"Unsupported constant pool tag \" + tag);" +
            "    }" +
            "    cp[i] = entry;" +
            "  }" +
            "  function utf(index) {" +
            "    if (!cp[index] || cp[index].tag !== 1) throw new Error(\"Invalid UTF-8 constant pool reference \" + index);" +
            "    return cp[index].value;" +
            "  }" +
            "  function className(index) {" +
            "    if (!cp[index] || cp[index].tag !== 7) throw new Error(\"Invalid class constant pool reference \" + index);" +
            "    return utf(cp[index].index);" +
            "  }" +
            "  var access = u2();" +
            "  var thisClass = className(u2());" +
            "  var superIndex = u2();" +
            "  var superClass = superIndex ? className(superIndex) : null;" +
            "  var interfaceCount = u2();" +
            "  var interfaces = [];" +
            "  for (var j = 0; j < interfaceCount; ++j) interfaces.push(className(u2()));" +
            "  function readAnnotationValue() {" +
            "    var tag = String.fromCharCode(u1());" +
            "    if (tag === \"B\" || tag === \"C\" || tag === \"D\" || tag === \"F\" || tag === \"I\" || tag === \"J\" || tag === \"S\" || tag === \"Z\" || tag === \"s\" || tag === \"c\") return { tag: tag, constantIndex: u2() };" +
            "    if (tag === \"e\") return { tag: tag, typeName: utf(u2()), constantName: utf(u2()) };" +
            "    if (tag === \"@\") return { tag: tag, annotation: readAnnotation() };" +
            "    if (tag === \"[\") { var count = u2(), values = []; for (var i = 0; i < count; ++i) values.push(readAnnotationValue()); return { tag: tag, values: values }; }" +
            "    throw new Error(\"Invalid annotation element tag: \" + tag);" +
            "  }" +
            "  function readAnnotation() {" +
            "    var descriptor = utf(u2()), count = u2(), values = [];" +
            "    for (var i = 0; i < count; ++i) values.push({ name: utf(u2()), value: readAnnotationValue() });" +
            "    return { descriptor: descriptor, values: values };" +
            "  }" +
            "  function readAnnotations(end) {" +
            "    var count = u2(), values = [];" +
            "    for (var i = 0; i < count; ++i) values.push(readAnnotation());" +
            "    if (offset !== end) throw new Error(\"Malformed annotation attribute\");" +
            "    return values;" +
            "  }" +
            "  function readMembers() {" +
            "    var count = u2();" +
            "    var members = [];" +
            "    for (var k = 0; k < count; ++k) {" +
            "      var memberAccess = u2();" +
            "      var name = utf(u2());" +
            "      var descriptor = utf(u2());" +
            "      var attrCount = u2();" +
            "      var attributes = [];" +
            "      var annotations = [];" +
            "      var code = null;" +
            "      for (var a = 0; a < attrCount; ++a) {" +
            "        var attrName = utf(u2());" +
            "        var attrLength = u4();" +
            "        var end = offset + attrLength;" +
            "        need(attrLength);" +
            "        attributes.push(attrName);" +
            "        if (attrName === \"Code\") {" +
            "          var maxStack = u2();" +
            "          var maxLocals = u2();" +
            "          var codeLength = u4();" +
            "          if (codeLength > attrLength) throw new Error(\"Invalid Code attribute length\");" +
            "          need(codeLength);" +
            "          var codeBytes = Array.prototype.slice.call(bytes.subarray(offset, offset + codeLength));" +
            "          offset += codeLength;" +
            "          var exceptionCount = u2();" +
            "          var exceptions = [];" +
            "          for (var e = 0; e < exceptionCount; ++e) {" +
            "            exceptions.push({ start: u2(), end: u2(), handler: u2(), catchType: u2() });" +
            "          }" +
            "          var nestedCount = u2();" +
            "          var nested = [];" +
            "          for (var n = 0; n < nestedCount; ++n) {" +
            "            var nestedName = utf(u2());" +
            "            var nestedLength = u4();" +
            "            nested.push(nestedName);" +
            "            skip(nestedLength);" +
            "          }" +
            "          if (offset !== end) throw new Error(\"Malformed Code attribute length\");" +
            "          code = { maxStack: maxStack, maxLocals: maxLocals, bytes: codeBytes, exceptions: exceptions, attributes: nested };" +
            "        } else if (attrName === \"RuntimeVisibleAnnotations\" || attrName === \"RuntimeInvisibleAnnotations\") {" +
            "          annotations = annotations.concat(readAnnotations(end));" +
            "        } else {" +
            "          skip(attrLength);" +
            "        }" +
            "        if (offset !== end) throw new Error(\"Malformed \" + attrName + \" attribute\");" +
            "      }" +
            "      members.push({ access: memberAccess, name: name, descriptor: descriptor, attributes: attributes, annotations: annotations, code: code });" +
            "    }" +
            "    return members;" +
            "  }" +
            "  var fields = readMembers();" +
            "  var methods = readMembers();" +
            "  var classAttributeCount = u2();" +
            "  var classAttributes = [];" +
            "  var classAnnotations = [];" +
            "  for (var c = 0; c < classAttributeCount; ++c) {" +
            "    var name = utf(u2());" +
            "    var length = u4();" +
            "    classAttributes.push(name);" +
            "    var attributeEnd = offset + length;" +
            "    need(length);" +
            "    if (name === \"RuntimeVisibleAnnotations\" || name === \"RuntimeInvisibleAnnotations\") {" +
            "      classAnnotations = classAnnotations.concat(readAnnotations(attributeEnd));" +
            "    } else {" +
            "      skip(length);" +
            "    }" +
            "  }" +
            "  if (offset !== bytes.length) throw new Error(\"Unexpected trailing bytes in class file\");" +
            "  return Object.freeze({" +
            "    minorVersion: minorVersion," +
            "    majorVersion: majorVersion," +
            "    access: access," +
            "    name: thisClass," +
            "    superName: superClass," +
            "    interfaces: interfaces," +
            "    annotations: classAnnotations," +
            "    constantPool: cp," +
            "    fields: fields," +
            "    methods: methods," +
            "    attributes: classAttributes" +
            "  });" +
            "};" +
            "runtime.decodeBytecode = function(input) {" +
            "  if (!Array.isArray(input) && !ArrayBuffer.isView(input)) throw new TypeError(\"Expected method Code bytes\");" +
            "  var bytes = input instanceof Uint8Array ? input : new Uint8Array(input);" +
            "  var view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);" +
            "  var names = (\"nop aconst_null iconst_m1 iconst_0 iconst_1 iconst_2 iconst_3 iconst_4 iconst_5 lconst_0 lconst_1 fconst_0 fconst_1 fconst_2 dconst_0 dconst_1 bipush sipush ldc ldc_w ldc2_w iload lload fload dload aload iload_0 iload_1 iload_2 iload_3 lload_0 lload_1 lload_2 lload_3 fload_0 fload_1 fload_2 fload_3 dload_0 dload_1 dload_2 dload_3 aload_0 aload_1 aload_2 aload_3 iaload laload faload daload aaload baload caload saload istore lstore fstore dstore astore istore_0 istore_1 istore_2 istore_3 lstore_0 lstore_1 lstore_2 lstore_3 fstore_0 fstore_1 fstore_2 fstore_3 dstore_0 dstore_1 dstore_2 dstore_3 astore_0 astore_1 astore_2 astore_3 iastore lastore fastore dastore aastore bastore castore sastore pop pop2 dup dup_x1 dup_x2 dup2 dup2_x1 dup2_x2 swap iadd ladd fadd dadd isub lsub fsub dsub imul lmul fmul dmul idiv ldiv fdiv ddiv irem lrem frem drem ineg lneg fneg dneg ishl lshl ishr lshr iushr lushr iand land ior lor ixor lxor iinc i2l i2f i2d l2i l2f l2d f2i f2l f2d d2i d2l d2f i2b i2c i2s lcmp fcmpl fcmpg dcmpl dcmpg ifeq ifne iflt ifge ifgt ifle if_icmpeq if_icmpne if_icmplt if_icmpge if_icmpgt if_icmple if_acmpeq if_acmpne goto jsr ret tableswitch lookupswitch ireturn lreturn freturn dreturn areturn return getstatic putstatic getfield putfield invokevirtual invokespecial invokestatic invokeinterface invokedynamic new newarray anewarray arraylength athrow checkcast instanceof monitorenter monitorexit wide multianewarray ifnull ifnonnull goto_w jsr_w\").split(\" \");" +
            "  var result = [], pc = 0;" +
            "  function u1(pos) { if (pos >= bytes.length) throw new Error(\"Truncated bytecode at \" + pos); return bytes[pos]; }" +
            "  function u2(pos) { if (pos + 2 > bytes.length) throw new Error(\"Truncated bytecode at \" + pos); return view.getUint16(pos, false); }" +
            "  function s2(pos) { if (pos + 2 > bytes.length) throw new Error(\"Truncated bytecode at \" + pos); return view.getInt16(pos, false); }" +
            "  function s4(pos) { if (pos + 4 > bytes.length) throw new Error(\"Truncated bytecode at \" + pos); return view.getInt32(pos, false); }" +
            "  while (pc < bytes.length) {" +
            "    var start = pc, opcode = u1(pc++), name = names[opcode];" +
            "    if (!name) throw new Error(\"Unknown or reserved JVM opcode \" + opcode + \" at \" + start);" +
            "    var operands = [], target = null;" +
            "    if (opcode === 170 || opcode === 171) {" +
            "      while ((pc & 3) !== 0) { u1(pc); ++pc; }" +
            "      var defaultOffset = s4(pc); pc += 4;" +
            "      if (opcode === 170) {" +
            "        var low = s4(pc); pc += 4;" +
            "        var high = s4(pc); pc += 4;" +
            "        var count = high - low + 1;" +
            "        if (count < 0 || count > 65536) throw new Error(\"Invalid tableswitch range at \" + start);" +
            "        var cases = [];" +
            "        for (var t = 0; t < count; ++t) { cases.push({ value: low + t, target: start + s4(pc) }); pc += 4; }" +
            "        operands = [{ defaultTarget: start + defaultOffset, low: low, high: high, cases: cases }];" +
            "      } else {" +
            "        var pairs = s4(pc); pc += 4;" +
            "        if (pairs < 0 || pairs > 65536) throw new Error(\"Invalid lookupswitch pair count at \" + start);" +
            "        var matches = [];" +
            "        for (var q = 0; q < pairs; ++q) { var match = s4(pc); pc += 4; matches.push({ value: match, target: start + s4(pc) }); pc += 4; }" +
            "        operands = [{ defaultTarget: start + defaultOffset, pairs: matches }];" +
            "      }" +
            "    } else if (opcode === 196) {" +
            "      var modified = u1(pc++);" +
            "      var modifiedName = names[modified];" +
            "      if (modified !== 21 && modified !== 22 && modified !== 23 && modified !== 24 && modified !== 25 && modified !== 54 && modified !== 55 && modified !== 56 && modified !== 57 && modified !== 58 && modified !== 169 && modified !== 132) throw new Error(\"Invalid wide opcode \" + modified);" +
            "      var index = u2(pc); pc += 2;" +
            "      operands = [index];" +
            "      if (modified === 132) { operands.push(s2(pc)); pc += 2; }" +
            "      name = \"wide \" + modifiedName;" +
            "    } else {" +
            "      var length = 1;" +
            "      if (opcode === 16 || opcode === 18 || (opcode >= 21 && opcode <= 25) || (opcode >= 54 && opcode <= 58) || opcode === 169 || opcode === 188) length = 2;" +
            "      else if (opcode === 17 || opcode === 19 || opcode === 20 || opcode === 132 || (opcode >= 153 && opcode <= 168) || (opcode >= 178 && opcode <= 184) || opcode === 187 || opcode === 189 || opcode === 192 || opcode === 193 || opcode === 198 || opcode === 199) length = 3;" +
            "      else if (opcode === 185 || opcode === 186 || opcode === 200 || opcode === 201) length = 5;" +
            "      else if (opcode === 197) length = 4;" +
            "      if (pc - start + length - 1 > bytes.length - start) throw new Error(\"Truncated operands for \" + name + \" at \" + start);" +
            "      if (length > 1) {" +
            "        for (var b = 0; b < length - 1; ++b) operands.push(u1(pc++));" +
            "        if ((opcode >= 153 && opcode <= 168) || opcode === 198 || opcode === 199) target = start + s2(start + 1);" +
            "        else if (opcode === 200 || opcode === 201) target = start + s4(start + 1);" +
            "      }" +
            "    }" +
            "    if (pc > bytes.length) throw new Error(\"Instruction extends beyond method bytecode at \" + start);" +
            "    result.push({ offset: start, opcode: opcode, name: name, operands: operands, target: target, length: pc - start });" +
            "  }" +
            "  return result;" +
            "};" +
            "runtime.inspectJar = function(input) {" +
            "  var promise;" +
            "  if (input instanceof ArrayBuffer) promise = Promise.resolve(input);" +
            "  else if (ArrayBuffer.isView(input)) promise = Promise.resolve(input.buffer.slice(input.byteOffset, input.byteOffset + input.byteLength));" +
            "  else if (input && typeof input.arrayBuffer === \"function\") promise = input.arrayBuffer();" +
            "  else return Promise.reject(new TypeError(\"Expected a JAR File, Blob, or buffer\"));" +
            "  return promise.then(function(buffer) {" +
            "    if (buffer.byteLength > 67108864) throw new Error(\"JAR exceeds the 64 MiB limit\");" +
            "    var bytes = new Uint8Array(buffer), view = new DataView(buffer);" +
            "    var minimum = Math.max(0, bytes.length - 65557), end = -1;" +
            "    for (var p = bytes.length - 22; p >= minimum; --p) if (view.getUint32(p, true) === 0x06054b50) { end = p; break; }" +
            "    if (end < 0) throw new Error(\"Invalid JAR: ZIP end record not found\");" +
            "    if (view.getUint16(end + 4, true) !== 0 || view.getUint16(end + 6, true) !== 0) throw new Error(\"Multi-disk ZIP archives are not supported\");" +
            "    var count = view.getUint16(end + 10, true), centralSize = view.getUint32(end + 12, true), centralOffset = view.getUint32(end + 16, true);" +
            "    if (count === 0xffff || centralSize === 0xffffffff || centralOffset === 0xffffffff) throw new Error(\"ZIP64 archives are not supported yet\");" +
            "    var centralEnd = centralOffset + centralSize;" +
            "    if (centralEnd > end || centralEnd > bytes.length) throw new Error(\"Invalid JAR central directory bounds\");" +
            "    var cursor = centralOffset, entries = [];" +
            "    for (var i = 0; i < count; ++i) {" +
            "      if (cursor + 46 > centralEnd || view.getUint32(cursor, true) !== 0x02014b50) throw new Error(\"Invalid JAR central directory\");" +
            "      var flags = view.getUint16(cursor + 8, true), method = view.getUint16(cursor + 10, true);" +
            "      var compressedSize = view.getUint32(cursor + 20, true), size = view.getUint32(cursor + 24, true);" +
            "      var nameLength = view.getUint16(cursor + 28, true), extraLength = view.getUint16(cursor + 30, true), commentLength = view.getUint16(cursor + 32, true);" +
            "      var localOffset = view.getUint32(cursor + 42, true), recordEnd = cursor + 46 + nameLength + extraLength + commentLength;" +
            "      if (recordEnd > centralEnd) throw new Error(\"Truncated ZIP central directory entry\");" +
            "      var name = new TextDecoder(\"utf-8\").decode(bytes.subarray(cursor + 46, cursor + 46 + nameLength));" +
            "      if (name.endsWith(\".class\") && name.indexOf(\"/\") !== 0 && name.indexOf(\"../\") === -1) {" +
            "        if (entries.length >= 128) throw new Error(\"JAR class inspection is limited to 128 class files\");" +
            "        if (size > 16777216) throw new Error(\"Class file exceeds the 16 MiB limit: \" + name);" +
            "        entries.push({ name: name, flags: flags, method: method, compressedSize: compressedSize, size: size, localOffset: localOffset });" +
            "      }" +
            "      cursor = recordEnd;" +
            "    }" +
            "    if (cursor !== centralEnd) throw new Error(\"Central directory size does not match its entries\");" +
            "    if (entries.reduce(function(sum, entry) { return sum + entry.size; }, 0) > 33554432) throw new Error(\"Class files exceed the 32 MiB inspection limit\");" +
            "    function extract(entry) {" +
            "      if ((entry.flags & 1) !== 0) return Promise.reject(new Error(\"Encrypted class entry: \" + entry.name));" +
            "      if (entry.localOffset + 30 > bytes.length || view.getUint32(entry.localOffset, true) !== 0x04034b50) return Promise.reject(new Error(\"Invalid local header: \" + entry.name));" +
            "      var nameLength = view.getUint16(entry.localOffset + 26, true), extraLength = view.getUint16(entry.localOffset + 28, true);" +
            "      var start = entry.localOffset + 30 + nameLength + extraLength, finish = start + entry.compressedSize;" +
            "      if (finish > bytes.length) return Promise.reject(new Error(\"Class data out of bounds: \" + entry.name));" +
            "      var compressed = bytes.subarray(start, finish);" +
            "      if (entry.method === 0) {" +
            "        if (entry.compressedSize !== entry.size) return Promise.reject(new Error(\"Invalid stored class size: \" + entry.name));" +
            "        return Promise.resolve(compressed.slice().buffer);" +
            "      }" +
            "      if (entry.method !== 8) return Promise.reject(new Error(\"Unsupported compression method \" + entry.method + \": \" + entry.name));" +
            "      if (typeof DecompressionStream === \"undefined\") return Promise.reject(new Error(\"Browser ZIP decompression is unavailable\"));" +
            "      var stream;" +
            "      try { stream = new Blob([compressed]).stream().pipeThrough(new DecompressionStream(\"deflate-raw\")); }" +
            "      catch (error) { return Promise.reject(new Error(\"Could not decompress \" + entry.name + \": \" + error.message)); }" +
            "      return new Response(stream).arrayBuffer().then(function(result) {" +
            "        if (result.byteLength !== entry.size) throw new Error(\"Class size mismatch: \" + entry.name);" +
            "        return result;" +
            "      });" +
            "    }" +
            "    var results = [], chain = Promise.resolve();" +
            "    entries.forEach(function(entry) {" +
            "      chain = chain.then(function() {" +
            "        return extract(entry).then(function(classBuffer) {" +
            "          var parsed = runtime.parseClassFile(classBuffer);" +
            "          results.push({" +
            "            path: entry.name, name: parsed.name, superName: parsed.superName," +
            "            interfaces: parsed.interfaces, majorVersion: parsed.majorVersion," +
            "            annotations: parsed.annotations.map(function(annotation) { return annotation.descriptor; })," +
            "            constantPoolSize: parsed.constantPool.length - 1," +
            "            fields: parsed.fields.map(function(field) {" +
            "              return { name: field.name, descriptor: field.descriptor, annotations: field.annotations.map(function(annotation) { return annotation.descriptor; }) };" +
            "            })," +
            "            methods: parsed.methods.map(function(method) {" +
            "              var instructions = method.code ? runtime.decodeBytecode(method.code.bytes) : [];" +
            "              return { name: method.name, descriptor: method.descriptor, access: method.access, annotations: method.annotations.map(function(annotation) { return annotation.descriptor; }), hasCode: !!method.code, codeLength: method.code ? method.code.bytes.length : 0, instructionCount: instructions.length, instructionPreview: instructions.slice(0, 24).map(function(instruction) { return instruction.name; }) };" +
            "            })" +
            "          });" +
            "        });" +
            "      });" +
            "    });" +
            "    return chain.then(function() { return results; });" +
            "  });" +
            "};" +
            "runtime.dispatch = function(name, context) {" +
            "  var list = listeners[name];" +
            "  if (!list || list.length === 0) return true;" +
            "  var snapshot = list.slice();" +
            "  for (var i = 0; i < snapshot.length; ++i) {" +
            "    try {" +
            "      if (snapshot[i](context) === false) return false;" +
            "    } catch (error) {" +
            "      if (typeof console !== 'undefined' && console.error) {" +
            "        console.error('[Updraft Mod Runtime] Hook listener failed:', name, error);" +
            "      }" +
            "    }" +
            "  }" +
            "  return true;" +
            "};" +
            "root.updraftModRuntime = runtime;"
    )
    private static native void ensureRuntime0();

    public static void openModMenu() {
        ensureRuntime0();
        openModMenu0();
    }

    @JSBody(params = {}, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "root.updraftModRuntime.openModMenu();"
    )
    private static native void openModMenu0();

    @JSBody(params = { "eventName" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "return root.updraftModRuntime.dispatch(eventName);"
    )
    private static native boolean dispatch0(String eventName);

    @JSBody(params = { "entityId", "x", "y", "z", "yaw", "sprinting" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var context = Object.freeze({" +
            "  entityId: entityId," +
            "  position: Object.freeze({ x: x, y: y, z: z })," +
            "  yaw: yaw," +
            "  sprinting: sprinting" +
            "});" +
            "return root.updraftModRuntime.dispatch('living_entity.jump', context);"
    )
    private static native boolean dispatchLivingEntityJump0(int entityId, double x, double y, double z, float yaw, boolean sprinting);
}
