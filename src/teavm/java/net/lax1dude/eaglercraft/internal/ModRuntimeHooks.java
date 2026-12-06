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
