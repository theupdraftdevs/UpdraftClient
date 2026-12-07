(function () {
  'use strict';

  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  function descriptorArguments(descriptor) {
    if (typeof descriptor !== 'string' || descriptor.charAt(0) !== '(') {
      throw new Error('Invalid injector method descriptor');
    }
    var args = [];
    var i = 1;
    while (i < descriptor.length && descriptor.charAt(i) !== ')') {
      var start = i;
      while (descriptor.charAt(i) === '[') i++;
      if (descriptor.charAt(i) === 'L') {
        var end = descriptor.indexOf(';', i);
        if (end < 0) throw new Error('Invalid injector method descriptor');
        i = end + 1;
      } else {
        if ('BCDFIJSZ'.indexOf(descriptor.charAt(i)) < 0) {
          throw new Error('Invalid injector method descriptor');
        }
        i++;
      }
      args.push(descriptor.slice(start, i));
    }
    if (descriptor.charAt(i) !== ')') throw new Error('Invalid injector method descriptor');
    return args;
  }

  function isCallbackInfo(type) {
    return type === 'Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;' ||
      type === 'Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;';
  }

  runtime.createMixinDispatcher = function (javaRuntime, plans, options) {
    options = options || {};
    if (!javaRuntime || typeof javaRuntime.invokeStaticByName !== 'function') {
      throw new TypeError('A JavaRuntime with static invocation support is required for Mixin dispatch');
    }

    var entries = [];
    var callbackInfoClass = 'org/spongepowered/asm/mixin/injection/callback/CallbackInfo';
    var callbackInfoReturnableClass = 'org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable';

    javaRuntime.registerHostClass(callbackInfoClass, 'java/lang/Object');
    javaRuntime.registerHostMethod(callbackInfoClass, 'isCancelled', '()Z', function (receiver) {
      return !!(receiver.__callbackInfo && receiver.__callbackInfo.cancelled);
    });
    javaRuntime.registerHostMethod(callbackInfoClass, 'cancel', '()V', function (receiver) {
      if (!receiver.__callbackInfo || !receiver.__callbackInfo.cancellable) {
        javaRuntime.throwJava('org/spongepowered/asm/mixin/injection/throwables/InjectionError',
          'The callback is not cancellable');
      }
      receiver.__callbackInfo.cancelled = true;
    });
    javaRuntime.registerHostClass(callbackInfoReturnableClass, callbackInfoClass);

    (plans || []).forEach(function (plan) {
      if (plan.shadows && plan.shadows.length) {
        if (plan.required) {
          throw new Error('Required Mixin uses @Shadow members before target-object binding is available: ' +
            plan.className);
        }
        return;
      }
      (plan.injectors || []).forEach(function (injector) {
        if (!injector.supported) {
          if (plan.required) {
            throw new Error('Required Mixin injector is unsupported: ' +
              plan.className + '.' + injector.injector + ' (' + injector.reason + ')');
          }
          return;
        }
        if (injector.point !== 'HEAD' && injector.point !== 'RETURN') return;
        var args = descriptorArguments(injector.descriptor);
        var callbackType = args.length ? args[args.length - 1] : null;
        if (!isCallbackInfo(callbackType)) {
          if (plan.required) {
            throw new Error('Required Mixin injector must end with CallbackInfo: ' +
              plan.className + '.' + injector.injector);
          }
          return;
        }
        // Instance injectors need the real target object as their receiver.
        // Until the game-to-interpreter object bridge exists, never construct a
        // detached mixin instance and pretend it has target state.
        if (!injector.isStatic) {
          var instanceMessage = 'Instance Mixin injector requires target-object binding: ' +
            plan.className + '.' + injector.injector;
          if (plan.required) throw new Error(instanceMessage);
          return;
        }
        var methodArgs = args.slice(0, -1);
        entries.push({
          plan: plan,
          injector: injector,
          methodArgs: methodArgs,
          callbackType: callbackType
        });
      });
    });

    function matches(entry, targetClass, targetMethod, targetDescriptor, point) {
      if (entry.plan.targets.indexOf(targetClass) < 0) return false;
      if (entry.injector.point !== point) return false;
      return entry.injector.methods.some(function (selector) {
        var paren = selector.indexOf('(');
        if ((paren < 0 ? selector : selector.slice(0, paren)) !== targetMethod) return false;
        // A selector without a descriptor intentionally matches all overloads.
        // A fully-qualified selector must match the exact JVM descriptor.
        return paren < 0 || selector.slice(paren) === targetDescriptor;
      });
    }

    function createCallbackInfo(entry) {
      var className = entry.callbackType.indexOf('CallbackInfoReturnable') >= 0 ?
        callbackInfoReturnableClass : callbackInfoClass;
      return {
        __javaObject: javaRuntime.ensureHostClass(className),
        __hostClass: className,
        __callbackInfo: {
          id: entry.plan.className + ':' + entry.injector.injector,
          cancellable: !!entry.injector.cancellable,
          cancelled: false,
          returnValue: null
        }
      };
    }

    function invoke(entry, targetArgs) {
      var callbackInfo = createCallbackInfo(entry);
      var callArgs = entry.methodArgs.length ?
        targetArgs.slice(Math.max(0, targetArgs.length - entry.methodArgs.length)) : [];
      while (callArgs.length < entry.methodArgs.length) callArgs.unshift(null);
      callArgs.push(callbackInfo);

      var method = entry.injector;
      if (method.isStatic) {
        javaRuntime.invokeStaticByName(entry.plan.className, method.injector,
          method.descriptor, callArgs);
      }
      return callbackInfo.__callbackInfo.cancelled;
    }

    return Object.freeze({
      count: entries.length,
      dispatch: function (targetClass, targetMethod, targetDescriptor, point, targetArgs) {
        var cancelled = false;
        var args = Array.isArray(targetArgs) ? targetArgs : [];
        entries.forEach(function (entry) {
          if (matches(entry, targetClass, targetMethod, targetDescriptor, point)) {
            if (invoke(entry, args)) cancelled = true;
          }
        });
        return !cancelled;
      }
    });
  };

  runtime.parseMixinMethodArguments = descriptorArguments;
})();