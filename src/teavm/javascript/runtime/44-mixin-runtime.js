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
    function callbackState(receiver) {
      if (!receiver || !receiver.__callbackInfo) {
        javaRuntime.throwJava('java/lang/IllegalStateException', 'Invalid Mixin callback object');
      }
      return receiver.__callbackInfo;
    }
    function cancelCallback(receiver) {
      var callback = callbackState(receiver);
      if (!callback.cancellable) {
        javaRuntime.throwJava('org/spongepowered/asm/mixin/injection/throwables/InjectionError',
          'The callback is not cancellable');
      }
      callback.cancelled = true;
    }
    javaRuntime.registerHostMethod(callbackInfoClass, 'getId', '()Ljava/lang/String;', function (receiver) {
      return callbackState(receiver).id;
    });
    javaRuntime.registerHostMethod(callbackInfoClass, 'isCancellable', '()Z', function (receiver) {
      return !!callbackState(receiver).cancellable;
    });
    javaRuntime.registerHostMethod(callbackInfoClass, 'isCancelled', '()Z', function (receiver) {
      return !!callbackState(receiver).cancelled;
    });
    javaRuntime.registerHostMethod(callbackInfoClass, 'cancel', '()V', cancelCallback);
    javaRuntime.registerHostClass(callbackInfoReturnableClass, callbackInfoClass);
    javaRuntime.registerHostMethod(callbackInfoReturnableClass, 'getReturnValue', '()Ljava/lang/Object;', function (receiver) {
      return callbackState(receiver).returnValue;
    });
    javaRuntime.registerHostMethod(callbackInfoReturnableClass, 'setReturnValue', '(Ljava/lang/Object;)V', function (receiver, value) {
      var callback = callbackState(receiver);
      cancelCallback(receiver);
      callback.returnValue = value;
    });
    [
      ['Z', 'Boolean'], ['B', 'Byte'], ['C', 'Character'], ['S', 'Short'],
      ['I', 'Integer'], ['J', 'Long'], ['F', 'Float'], ['D', 'Double']
    ].forEach(function (type) {
      javaRuntime.registerHostMethod(callbackInfoReturnableClass, 'getReturnValue' + type[0], '()' + type[0], function (receiver) {
        return callbackState(receiver).returnValue;
      });
      javaRuntime.registerHostMethod(callbackInfoReturnableClass, 'setReturnValue' + type[0], '(' + type[0] + ')V', function (receiver, value) {
        var callback = callbackState(receiver);
        cancelCallback(receiver);
        callback.returnValue = value;
      });
    });

    var errors = [];
    function reject(plan, message) {
      errors.push({ className: plan.className, message: message, required: !!plan.required });
    }

    (plans || []).forEach(function (plan) {
      if (plan.shadows && plan.shadows.length) {
        if (plan.required) {
          reject(plan, 'Required Mixin uses @Shadow members before target-object binding is available: ' +
            plan.className);
        }
        return;
      }
      if (plan.unsupportedMembers && plan.unsupportedMembers.length) {
        var unsupported = plan.unsupportedMembers[0];
        if (plan.required) {
          reject(plan, 'Required Mixin uses unsupported ' + unsupported.annotation + ' member: ' +
            plan.className + '.' + unsupported.name);
        }
        return;
      }
      (plan.injectors || []).forEach(function (injector) {
        if (!injector.supported) {
          if (plan.required) {
            reject(plan, 'Required Mixin injector is unsupported: ' +
              plan.className + '.' + injector.injector + ' (' + injector.reason + ')');
          }
          return;
        }
        if (injector.point !== 'HEAD' && injector.point !== 'RETURN' && injector.point !== 'TAIL') return;
        var args = descriptorArguments(injector.descriptor);
        var callbackType = args.length ? args[args.length - 1] : null;
        if (!isCallbackInfo(callbackType)) {
          if (plan.required) {
            reject(plan, 'Required Mixin injector must end with CallbackInfo: ' +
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
          if (plan.required) reject(plan, instanceMessage);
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

    // @At("RETURN") runs before every return and @At("TAIL") only before the
    // final one. The bridged hook is a single method-end return, so both map to
    // the same RETURN dispatch.
    function pointMatches(injectorPoint, point) {
      if (injectorPoint === point) return true;
      return point === 'RETURN' && injectorPoint === 'TAIL';
    }

    function matches(entry, targetClass, targetMethod, targetDescriptor, point) {
      if (entry.plan.targets.indexOf(targetClass) < 0) return false;
      if (!pointMatches(entry.injector.point, point)) return false;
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

    if (errors.length && !(options && options.continueOnError)) {
      throw new Error(errors[0].message);
    }

    return Object.freeze({
      count: entries.length,
      errors: Object.freeze(errors),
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