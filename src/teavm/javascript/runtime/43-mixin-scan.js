(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;
  var MIXIN_ANNOTATION = 'Lorg/spongepowered/asm/mixin/Mixin;';
  var INJECT_ANNOTATION = 'Lorg/spongepowered/asm/mixin/injection/Inject;';
  var AT_ANNOTATION = 'Lorg/spongepowered/asm/mixin/injection/At;';
  var SHADOW_ANNOTATION = 'Lorg/spongepowered/asm/mixin/Shadow;';
  var UNSUPPORTED_MEMBER_ANNOTATIONS = {
    'Lorg/spongepowered/asm/mixin/Overwrite;': '@Overwrite',
    'Lorg/spongepowered/asm/mixin/Unique;': '@Unique',
    'Lorg/spongepowered/asm/mixin/gen/Accessor;': '@Accessor',
    'Lorg/spongepowered/asm/mixin/gen/Invoker;': '@Invoker',
    'Lorg/spongepowered/asm/mixin/injection/Redirect;': '@Redirect',
    'Lorg/spongepowered/asm/mixin/injection/ModifyArg;': '@ModifyArg',
    'Lorg/spongepowered/asm/mixin/injection/ModifyArgs;': '@ModifyArgs',
    'Lorg/spongepowered/asm/mixin/injection/ModifyVariable;': '@ModifyVariable',
    'Lorg/spongepowered/asm/mixin/injection/ModifyConstant;': '@ModifyConstant'
  };

  function annotationValue(annotation, name) {
    for (var i = 0; i < annotation.values.length; i++) {
      if (annotation.values[i].name === name) return annotation.values[i].value;
    }
    return null;
  }
  function simpleValue(classFile, value) {
    if (!value) return null;
    if (value.tag === 's') return runtime.constantUtf8(classFile, value.constantIndex);
    // JVMS 4.7.16.1: a class element value normally points at a UTF-8
    // descriptor such as "Lnet/minecraft/entity/player/HungerManager;". Some
    // older producers point at a CONSTANT_Class instead, so follow it when
    // present.
    if (value.tag === 'c') {
      var entry = classFile.constantPool[value.constantIndex];
      if (entry && entry.tag === 7) entry = classFile.constantPool[entry.index];
      return entry && entry.tag === 1 ? entry.value : null;
    }
    if ('BCDFIJSZ'.indexOf(value.tag) !== -1) return runtime.resolveConstant(classFile, value.constantIndex);
    if (value.tag === 'e') return value.constantName;
    return null;
  }
  function arrayValues(classFile, value) {
    if (!value) return [];
    if (value.tag !== '[') return [simpleValue(classFile, value)];
    return value.values.map(function (item) { return simpleValue(classFile, item); });
  }
  // javac encodes array-valued annotation elements (for example @Inject.at()
  // which returns At[]) as a '[' element even when there is exactly one
  // annotation. Older/synthetic inputs may hand back the annotation directly,
  // so accept either shape and return the first nested annotation.
  function annotationElement(annotation, name) {
    var value = annotationValue(annotation, name);
    if (!value) return null;
    if (value.tag === '@') return value.annotation;
    if (value.tag === '[') {
      for (var i = 0; i < value.values.length; i++) {
        if (value.values[i] && value.values[i].tag === '@') return value.values[i].annotation;
      }
    }
    return null;
  }
  function classTarget(descriptor) {
    if (typeof descriptor !== 'string' || !descriptor.length) return null;
    if (descriptor.charAt(0) === 'L' && descriptor.charAt(descriptor.length - 1) === ';') {
      return descriptor.slice(1, -1);
    }
    return descriptor;
  }
  function parseMixinTargets(classFile) {
    var annotation = classFile.annotations.find(function (item) { return item.descriptor === MIXIN_ANNOTATION; });
    if (!annotation) return [];
    var targets = [];
    arrayValues(classFile, annotationValue(annotation, 'value')).forEach(function (value) {
      var target = classTarget(value);
      if (target && targets.indexOf(target) === -1) targets.push(target);
    });
    arrayValues(classFile, annotationValue(annotation, 'targets')).forEach(function (value) {
      if (typeof value === 'string' && value.length) {
        var target = value.split('.').join('/');
        if (targets.indexOf(target) === -1) targets.push(target);
      }
    });
    return targets;
  }
  function parseShadowMembers(classFile) {
    var shadows = [];
    (classFile.fields || []).concat(classFile.methods || []).forEach(function (member) {
      if (!Array.isArray(member.annotations)) return;
      if (member.annotations.some(function (annotation) {
        return annotation.descriptor === SHADOW_ANNOTATION;
      })) {
        shadows.push({
          name: member.name,
          descriptor: member.descriptor,
          kind: (classFile.fields || []).indexOf(member) >= 0 ? 'field' : 'method'
        });
      }
    });
    return shadows;
  }

  function parseUnsupportedMembers(classFile) {
    var unsupported = [];
    (classFile.fields || []).concat(classFile.methods || []).forEach(function (member) {
      (member.annotations || []).forEach(function (annotation) {
        var label = UNSUPPORTED_MEMBER_ANNOTATIONS[annotation.descriptor];
        if (!label) return;
        unsupported.push({
          name: member.name,
          descriptor: member.descriptor,
          kind: (classFile.fields || []).indexOf(member) >= 0 ? 'field' : 'method',
          annotation: label
        });
      });
    });
    return unsupported;
  }

  function parseInjectors(classFile) {
    var plans = [];
    classFile.methods.forEach(function (method) {
      method.annotations.forEach(function (annotation) {
        if (annotation.descriptor !== INJECT_ANNOTATION) return;
        var methodNames = arrayValues(classFile, annotationValue(annotation, 'method'))
          .filter(function (name) { return typeof name === 'string' && name.length > 0; });
        var at = annotationElement(annotation, 'at');
        if (!at || at.descriptor !== AT_ANNOTATION) {
          plans.push({ injector: method.name, descriptor: method.descriptor, isStatic: (method.access & 0x0008) !== 0, methods: methodNames,
            point: null, supported: false, reason: 'Missing or unsupported @At annotation' });
          return;
        }
        var point = simpleValue(classFile, annotationValue(at, 'value'));
        var target = simpleValue(classFile, annotationValue(at, 'target'));
        var ordinal = simpleValue(classFile, annotationValue(at, 'ordinal'));
        var supported = point === 'HEAD' || point === 'RETURN' || point === 'TAIL';
        plans.push({
          injector: method.name, descriptor: method.descriptor, isStatic: (method.access & 0x0008) !== 0, methods: methodNames,
          point: point, target: target, ordinal: ordinal,
          cancellable: simpleValue(classFile, annotationValue(annotation, 'cancellable')) === 1,
          require: simpleValue(classFile, annotationValue(annotation, 'require')),
          supported: supported,
          reason: supported ? null : 'Injection point ' + String(point) + ' is not implemented'
        });
      });
    });
    return plans;
  }
  runtime.inspectMixinClass = function (classFile, configPath) {
    if (!classFile || !Array.isArray(classFile.annotations) || !Array.isArray(classFile.methods)) {
      throw new TypeError('Expected a parsed Mixin class file');
    }
    var targets = parseMixinTargets(classFile);
    if (!targets.length) throw new Error(classFile.name + ' is listed as a Mixin but has no valid @Mixin targets');
    return Object.freeze({
      className: classFile.name, configPath: configPath,
      targets: Object.freeze(targets),
      shadows: Object.freeze(parseShadowMembers(classFile).map(function (member) { return Object.freeze(member); })),
      unsupportedMembers: Object.freeze(parseUnsupportedMembers(classFile).map(function (member) { return Object.freeze(member); })),
      injectors: Object.freeze(parseInjectors(classFile).map(function (plan) { return Object.freeze(plan); }))
    });
  };
})();
