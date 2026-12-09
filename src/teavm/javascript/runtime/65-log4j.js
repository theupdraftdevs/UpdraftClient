(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  // Minimal Log4j surface. Many Fabric mods call LogManager.getLogger in a
  // static initializer, so the class must exist before the mod can load.
  runtime.installLog4jBindings = function (jr) {
    var LOGGER = 'org/apache/logging/log4j/Logger';
    var LOG_MANAGER = 'org/apache/logging/log4j/LogManager';
    jr.registerHostClass(LOGGER, 'java/lang/Object');
    jr.registerHostClass(LOG_MANAGER, 'java/lang/Object');
    jr.registerHostClass('org/apache/logging/log4j/Level', 'java/lang/Object');

    function loggerObject(name) {
      return {
        __javaObject: jr.ensureHostClass(LOGGER),
        __hostClass: LOGGER,
        __loggerName: name || ''
      };
    }
    function text(args, index) {
      return args && args.length > index && args[index] !== null && args[index] !== undefined ? String(args[index]) : '';
    }

    jr.registerHostMethod(LOG_MANAGER, 'getLogger', '()L' + LOGGER + ';', function () {
      return loggerObject('');
    });
    jr.registerHostMethod(LOG_MANAGER, 'getLogger', '(Ljava/lang/String;)L' + LOGGER + ';', function (receiver, args) {
      return loggerObject(text(args, 0));
    });
    jr.registerHostMethod(LOG_MANAGER, 'getLogger', '(Ljava/lang/Class;)L' + LOGGER + ';', function (receiver, args) {
      var type = args && args.length ? args[0] : null;
      return loggerObject(type && type.__hostClass ? type.__hostClass : '');
    });
    jr.registerHostMethod(LOG_MANAGER, 'getRootLogger', '()L' + LOGGER + ';', function () {
      return loggerObject('root');
    });
    jr.registerHostMethod(LOG_MANAGER, 'getFormatterLogger', '(Ljava/lang/String;)L' + LOGGER + ';', function (receiver, args) {
      return loggerObject(text(args, 0));
    });
    jr.registerHostMethod(LOG_MANAGER, 'getFormatterLogger', '(Ljava/lang/Class;)L' + LOGGER + ';', function (receiver, args) {
      var type = args && args.length ? args[0] : null;
      return loggerObject(type && type.__hostClass ? type.__hostClass : '');
    });

    ['trace', 'debug', 'info', 'warn', 'error', 'fatal'].forEach(function (level) {
      jr.registerHostMethod(LOGGER, level, '(Ljava/lang/String;)V', function () {});
      jr.registerHostMethod(LOGGER, level, '(Ljava/lang/String;Ljava/lang/Object;)V', function () {});
      jr.registerHostMethod(LOGGER, level, '(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V', function () {});
      jr.registerHostMethod(LOGGER, level, '(Ljava/lang/String;[Ljava/lang/Object;)V', function () {});
      jr.registerHostMethod(LOGGER, level, '(Ljava/lang/String;Ljava/lang/Throwable;)V', function () {});
      var upper = level.charAt(0).toUpperCase() + level.slice(1);
      jr.registerHostMethod(LOGGER, 'is' + upper + 'Enabled', '()Z', function () { return false; });
    });
    jr.registerHostMethod(LOGGER, 'getName', '()Ljava/lang/String;', function (receiver) {
      return receiver && receiver.__loggerName ? receiver.__loggerName : '';
    });
    jr.registerHostMethod(LOGGER, 'isEnabled', '(Lorg/apache/logging/log4j/Level;)Z', function () { return false; });

    // java.util.logging is used by some libraries instead of Log4j.
    var JUL = 'java/util/logging/Logger';
    var JUL_LEVEL = 'java/util/logging/Level';
    jr.registerHostClass(JUL, 'java/lang/Object');
    jr.registerHostClass(JUL_LEVEL, 'java/lang/Object');
    ['SEVERE', 'WARNING', 'INFO', 'CONFIG', 'FINE', 'FINER', 'FINEST'].forEach(function (name) {
      jr.registerHostStaticField(JUL_LEVEL, name, 'L' + JUL_LEVEL + ';',
        { __javaObject: jr.ensureHostClass(JUL_LEVEL), __hostClass: JUL_LEVEL, __levelName: name });
    });
    jr.registerHostMethod(JUL, 'getLogger', '(Ljava/lang/String;)L' + JUL + ';', function (receiver, args) {
      return { __javaObject: jr.ensureHostClass(JUL), __hostClass: JUL, __loggerName: text(args, 0) };
    });
    jr.registerHostMethod(JUL, 'getLogger', '(Ljava/lang/String;Ljava/lang/String;)L' + JUL + ';', function (receiver, args) {
      return { __javaObject: jr.ensureHostClass(JUL), __hostClass: JUL, __loggerName: text(args, 0) };
    });
    ['info', 'warning', 'severe', 'fine', 'finer', 'finest', 'config'].forEach(function (level) {
      jr.registerHostMethod(JUL, level, '(Ljava/lang/String;)V', function () {});
    });
    jr.registerHostMethod(JUL, 'log', '(L' + JUL_LEVEL + ';Ljava/lang/String;)V', function () {});
    jr.registerHostMethod(JUL, 'setLevel', '(L' + JUL_LEVEL + ';)V', function () {});
  };
})();
