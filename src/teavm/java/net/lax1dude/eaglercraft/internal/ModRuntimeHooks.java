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
