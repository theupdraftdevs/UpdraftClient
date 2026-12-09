const test = require('node:test');
const assert = require('node:assert/strict');
const { loadRuntime } = require('./harness');
const { buildZip } = require('./zip-builder');
const { readClass } = require('./fixtures');

function jar(metadata, entries = []) {
  return buildZip([
    { name: 'fabric.mod.json', data: JSON.stringify(metadata) },
    ...entries.map(([name, data]) => ({ name, data: typeof data === 'string' ? data : data }))
  ]);
}

test('parses Fabric Mixin config declarations and configuration sections', () => {
  const { runtime } = loadRuntime();
  assert.deepEqual(
    Array.from(runtime.getMixinConfigPaths(['mixins.core.json', { config: 'mixins.client.json' }])),
    ['mixins.core.json', 'mixins.client.json']
  );
  const config = runtime.parseMixinConfig('mixins.core.json', JSON.stringify({
    required: true,
    minVersion: '0.8',
    package: 'example.mod.mixin',
    compatibilityLevel: 'JAVA_8',
    mixins: ['CommonMixin'],
    client: ['HudMixin'],
    server: [],
    refmap: 'example.refmap.json',
    injectors: { defaultRequire: 1 }
  }));
  assert.equal(config.required, true);
  assert.equal(config.package, 'example.mod.mixin');
  assert.deepEqual(Array.from(config.mixins), ['CommonMixin']);
  assert.deepEqual(Array.from(config.client), ['HudMixin']);
  assert.equal(config.defaultRequire, 1);
});

test('loads declared Mixin configs from the Fabric JAR before class registration', async () => {
  const { runtime } = loadRuntime();
  const loader = runtime.createModLoader();
  const mod = await loader.addJar(jar({
    schemaVersion: 1,
    id: 'mixinmod',
    version: '1.0.0',
    mixins: ['mixins.mixinmod.json']
  }, [['mixins.mixinmod.json', JSON.stringify({
    package: 'example.mixin',
    mixins: ['CommonMixin'],
    client: ['HudMixin']
  })]]));
  assert.equal(mod.status, 'loaded');
  assert.equal(mod.mixinConfigs.length, 1);
  assert.equal(mod.mixinConfigs[0].path, 'mixins.mixinmod.json');
  assert.deepEqual(Array.from(mod.mixinConfigs[0].client), ['HudMixin']);
});

test('rejects malformed and missing declared Mixin configs', async () => {
  const { runtime } = loadRuntime();
  const loader = runtime.createModLoader();
  await assert.rejects(loader.addJar(jar({
    schemaVersion: 1, id: 'missingmixin', version: '1.0.0',
    mixins: ['mixins.missing.json']
  })), /Missing Mixin config/);

  const secondLoader = runtime.createModLoader();
  await assert.rejects(secondLoader.addJar(jar({
    schemaVersion: 1, id: 'badmixin', version: '1.0.0',
    mixins: ['mixins.bad.json']
  }, [['mixins.bad.json', '{"package":7}']])), /invalid Mixin package/);
});

test('rejects unsafe Mixin config paths', () => {
  const { runtime } = loadRuntime();
  assert.throws(() => runtime.getMixinConfigPaths(['../escape.json']), /Invalid Mixin config path/);
  assert.throws(() => runtime.getMixinConfigPaths([{ config: '/absolute.json' }]), /Invalid Mixin config path/);
});

test('inspects Mixin targets and @Inject HEAD metadata from parsed annotations', () => {
  const { runtime } = loadRuntime();
  const classFile = {
    name: 'example/mixin/HudMixin',
    constantPool: [
      null,
      { tag: 1, value: 'Lnet/minecraft/client/Minecraft;' },
      { tag: 1, value: 'net/minecraft/client/Minecraft' },
      { tag: 1, value: 'render' },
      { tag: 3, value: 1 },
      { tag: 1, value: 'HEAD' }
    ],
    annotations: [{
      descriptor: 'Lorg/spongepowered/asm/mixin/Mixin;',
      values: [{ name: 'value', value: { tag: '[', values: [
        { tag: 'c', constantIndex: 1 }
      ] } }]
    }],
    fields: [{
      name: 'scaledWidth',
      descriptor: 'I',
      annotations: [{ descriptor: 'Lorg/spongepowered/asm/mixin/Shadow;', values: [] }]
    }],
    methods: [{
      name: 'onRender',
      descriptor: '(Lnet/minecraft/client/gui/MatrixStack;F)V',
      annotations: [{
        descriptor: 'Lorg/spongepowered/asm/mixin/injection/Inject;',
        values: [
          { name: 'method', value: { tag: '[', values: [{ tag: 's', constantIndex: 3 }] } },
          { name: 'at', value: { tag: '@', annotation: {
            descriptor: 'Lorg/spongepowered/asm/mixin/injection/At;',
            values: [{ name: 'value', value: { tag: 's', constantIndex: 5 } }]
          } } },
          { name: 'cancellable', value: { tag: 'Z', constantIndex: 4 } }
        ]
      }]
    }]
  };
  const plan = runtime.inspectMixinClass(classFile, 'mixins.example.json');
  assert.deepEqual(Array.from(plan.targets), ['net/minecraft/client/Minecraft']);
  assert.equal(plan.injectors.length, 1);
  assert.deepEqual(Array.from(plan.injectors[0].methods), ['render']);
  assert.equal(plan.injectors[0].point, 'HEAD');
  assert.equal(plan.injectors[0].cancellable, true);
  assert.equal(plan.injectors[0].supported, true);
  assert.deepEqual(Array.from(plan.shadows).map(member => member.name), ['scaledWidth']);
});

test('reads real javac-compiled @Inject at() arrays and TAIL points', () => {
  const { runtime } = loadRuntime();
  const classFile = runtime.parseClassFile(readClass('fixtures.mixin.HudMixin'));
  const plan = runtime.inspectMixinClass(classFile, 'mixins.hud.json');
  assert.deepEqual(Array.from(plan.targets), ['net/minecraft/client/gui/IngameGui']);
  assert.deepEqual(Array.from(plan.injectors).map((injector) => injector.point),
    ['HEAD', 'RETURN', 'TAIL']);
  assert.ok(plan.injectors.every((injector) => injector.supported));
  assert.deepEqual(Array.from(plan.injectors[0].methods), ['renderGameOverlay(F)V']);
  assert.equal(plan.injectors[0].cancellable, true);
  assert.equal(plan.injectors[0].isStatic, true);
  assert.equal(plan.shadows.length, 0);
});

test('reads javac-encoded @Mixin Class values', () => {
  const { runtime } = loadRuntime();
  const classFile = runtime.parseClassFile(readClass('fixtures.mixin.ValueMixin'));
  const plan = runtime.inspectMixinClass(classFile, 'mixins.value.json');
  assert.deepEqual(Array.from(plan.targets), ['net/minecraft/client/Minecraft']);
});

test('detects unsupported Mixin transformation annotations instead of silently ignoring them', () => {
  const { runtime } = loadRuntime();
  const classFile = {
    name: 'example/mixin/TransformMixin',
    constantPool: [
      null,
      { tag: 7, index: 2 },
      { tag: 1, value: 'example/Target' }
    ],
    annotations: [{
      descriptor: 'Lorg/spongepowered/asm/mixin/Mixin;',
      values: [{ name: 'value', value: { tag: '[', values: [
        { tag: 'c', constantIndex: 1 }
      ] } }]
    }],
    fields: [],
    methods: [{
      name: 'redirectRender',
      descriptor: '()V',
      annotations: [{
        descriptor: 'Lorg/spongepowered/asm/mixin/injection/Redirect;',
        values: []
      }]
    }, {
      name: 'getCounter',
      descriptor: '()I',
      annotations: [{
        descriptor: 'Lorg/spongepowered/asm/mixin/gen/Accessor;',
        values: []
      }]
    }]
  };
  const plan = runtime.inspectMixinClass(classFile, 'mixins.transform.json');
  assert.deepEqual(Array.from(plan.unsupportedMembers).map(member => member.annotation),
    ['@Redirect', '@Accessor']);
  assert.deepEqual(Array.from(plan.unsupportedMembers).map(member => member.name),
    ['redirectRender', 'getCounter']);
});

test('rejects required unsupported Mixin transformations and skips optional plans', () => {
  const { runtime } = loadRuntime();
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod() {},
    ensureHostClass(name) { return { name }; },
    invokeStaticByName() {}
  };
  const unsupported = [{
    name: 'redirectRender',
    descriptor: '()V',
    kind: 'method',
    annotation: '@Redirect'
  }];
  assert.throws(() => runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/TransformMixin',
    targets: ['example/Target'],
    required: true,
    unsupportedMembers: unsupported,
    injectors: []
  }]), /unsupported @Redirect member/);
  const optional = runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/OptionalTransformMixin',
    targets: ['example/Target'],
    required: false,
    unsupportedMembers: unsupported,
    injectors: []
  }]);
  assert.equal(optional.count, 0);
});

test('parses injector descriptors and dispatches matching HEAD/RETURN injections', () => {
  const { runtime } = loadRuntime();
  assert.deepEqual(
    Array.from(runtime.parseMixinMethodArguments('(FIIILorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V')),
    ['F', 'I', 'I', 'I', 'Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;']
  );

  const hostMethods = Object.create(null);
  const calls = [];
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod(owner, name, descriptor, fn) {
      hostMethods[owner + '.' + name + descriptor] = fn;
    },
    ensureHostClass(name) { return { name: name }; },
    invokeVirtualByName() {},
    invokeStaticByName(owner, name, descriptor, args) {
      calls.push({ owner, name, args });
      const callback = args[args.length - 1];
      hostMethods['org/spongepowered/asm/mixin/injection/callback/CallbackInfo.cancel()V'](callback);
    },
    throwJava(name, message) { throw new Error(name + ': ' + message); }
  };
  const dispatcher = runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/HudMixin',
    targets: ['net/minecraft/client/gui/IngameGui'],
    required: true,
    injectors: [{
      injector: 'onRender',
      descriptor: '(FLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V',
      isStatic: true,
      methods: ['renderGameOverlay(F)V'],
      point: 'HEAD',
      cancellable: true,
      supported: true
    }]
  }]);

  assert.equal(dispatcher.count, 1);
  assert.equal(dispatcher.dispatch('net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(F)V', 'HEAD', [0.5]), false);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].args[0], 0.5);
  assert.equal(dispatcher.dispatch('net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(F)V', 'RETURN', [0.5]), true);
  assert.equal(dispatcher.dispatch('net/minecraft/client/Minecraft', 'renderGameOverlay', '(F)V', 'HEAD', [0.5]), true);
  // A selector with a descriptor must not match a different overload.
  assert.equal(dispatcher.dispatch('net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(D)V', 'HEAD', [0.5]), true);
  // A descriptor-qualified selector must not run without a target descriptor.
  assert.equal(dispatcher.dispatch('net/minecraft/client/gui/IngameGui', 'renderGameOverlay', null, 'HEAD', [0.5]), true);
});

test('rejects required non-static injectors until target-object binding exists', () => {
  const { runtime } = loadRuntime();
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod() {},
    ensureHostClass(name) { return { name }; },
    invokeStaticByName() {},
    throwJava(name, message) { throw new Error(name + ': ' + message); }
  };
  assert.throws(() => runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/InstanceMixin',
    targets: ['net/minecraft/client/gui/IngameGui'],
    required: true,
    injectors: [{
      injector: 'onRender',
      descriptor: '(FLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V',
      isStatic: false,
      methods: ['renderGameOverlay(F)V'],
      point: 'HEAD',
      cancellable: false,
      supported: true
    }]
  }]), /requires target-object binding/);
});


test('forwards target JVM descriptors through the initialized mod loader', async () => {
  const { runtime } = loadRuntime();
  const loader = runtime.createModLoader();
  await loader.initialize();
  assert.equal(
    loader.dispatchMixinInjections(
      'net/minecraft/client/gui/IngameGui',
      'renderGameOverlay',
      '(F)V',
      'HEAD',
      [0.25]
    ),
    true
  );
});


test('rejects required Mixin plans containing unsupported Shadow members', () => {
  const { runtime } = loadRuntime();
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod() {},
    ensureHostClass(name) { return { name }; },
    invokeStaticByName() {}
  };
  assert.throws(() => runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/HudMixin',
    targets: ['net/minecraft/client/gui/IngameGui'],
    required: true,
    shadows: [{ kind: 'field', name: 'scaledWidth', descriptor: 'I' }],
    injectors: []
  }]), /uses @Shadow members before target-object binding/);
});


test('implements CallbackInfo metadata and CallbackInfoReturnable value accessors', () => {
  const { runtime } = loadRuntime();
  const hostMethods = Object.create(null);
  let callback;
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod(owner, name, descriptor, fn) {
      hostMethods[owner + '#' + name + descriptor] = fn;
    },
    ensureHostClass(name) { return { name }; },
    invokeStaticByName(owner, name, descriptor, args) {
      callback = args[args.length - 1];
      const call = (className, method, signature, values = []) =>
        hostMethods[className + '#' + method + signature](callback, ...values);
      assert.equal(call('org/spongepowered/asm/mixin/injection/callback/CallbackInfo',
        'getId', '()Ljava/lang/String;'), 'example/mixin/ReturnMixin:onTick');
      assert.equal(call('org/spongepowered/asm/mixin/injection/callback/CallbackInfo',
        'isCancellable', '()Z'), true);
      call('org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable',
        'setReturnValueI', '(I)V', [42]);
      assert.equal(call('org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable',
        'getReturnValueI', '()I'), 42);
      assert.equal(call('org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable',
        'getReturnValue', '()Ljava/lang/Object;'), 42);
      assert.equal(call('org/spongepowered/asm/mixin/injection/callback/CallbackInfo',
        'isCancelled', '()Z'), true);
    },
    throwJava(name, message) { throw new Error(name + ': ' + message); }
  };
  const dispatcher = runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/ReturnMixin',
    targets: ['example/Target'],
    required: true,
    injectors: [{
      injector: 'onTick',
      descriptor: '(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V',
      isStatic: true,
      methods: ['tick()V'],
      point: 'HEAD',
      cancellable: true,
      supported: true
    }]
  }]);
  assert.equal(dispatcher.dispatch('example/Target', 'tick', '()V', 'HEAD', []), false);
  assert.ok(callback);
});

test('CallbackInfoReturnable rejects setReturnValue when the callback is not cancellable', () => {
  const { runtime } = loadRuntime();
  const hostMethods = Object.create(null);
  const javaRuntime = {
    registerHostClass() {},
    registerHostMethod(owner, name, descriptor, fn) {
      hostMethods[owner + '#' + name + descriptor] = fn;
    },
    ensureHostClass(name) { return { name }; },
    invokeStaticByName(owner, name, descriptor, args) {
      const callback = args[args.length - 1];
      hostMethods['org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable#setReturnValueI(I)V'](callback, 7);
    },
    throwJava(name, message) { throw new Error(name + ': ' + message); }
  };
  const dispatcher = runtime.createMixinDispatcher(javaRuntime, [{
    className: 'example/mixin/NonCancellableMixin',
    targets: ['example/Target'],
    required: true,
    injectors: [{
      injector: 'onTick',
      descriptor: '(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V',
      isStatic: true,
      methods: ['tick()V'],
      point: 'HEAD',
      cancellable: false,
      supported: true
    }]
  }]);
  assert.throws(() => dispatcher.dispatch('example/Target', 'tick', '()V', 'HEAD', []),
    /callback is not cancellable/);
});

test('loads a real javac-compiled Mixin JAR and runs interpreted injectors', async () => {
  const { runtime } = loadRuntime();
  const loader = runtime.createModLoader();
  await loader.addJar(jar({
    schemaVersion: 1,
    id: 'hud-mixin',
    version: '1.0.0',
    mixins: ['mixins.hud.json']
  }, [
    ['mixins.hud.json', JSON.stringify({
      required: true,
      package: 'fixtures.mixin',
      mixins: ['HudMixin']
    })],
    ['fixtures/mixin/HudMixin.class', readClass('fixtures.mixin.HudMixin')]
  ]));

  const mods = await loader.initialize();
  assert.equal(mods[0].status, 'initialized', mods[0].error);
  const jr = loader.javaRuntime;

  // HEAD: the interpreted injector records the argument and stays uncancelled.
  assert.equal(loader.dispatchMixinInjections(
    'net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(F)V', 'HEAD', [0.5]), true);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'headCalls', 'I'), 1);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'lastPartialTicks', 'F'), 0.5);

  // RETURN: the @At("RETURN") and @At("TAIL") injectors both run at the
  // single bridged end-of-method return.
  assert.equal(loader.dispatchMixinInjections(
    'net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(F)V', 'RETURN', [0.5]), true);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'returnCalls', 'I'), 1);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'tailCalls', 'I'), 1);

  // A negative partial tick reaches the HEAD injector and cancels the hook.
  assert.equal(loader.dispatchMixinInjections(
    'net/minecraft/client/gui/IngameGui', 'renderGameOverlay', '(F)V', 'HEAD', [-2.0]), false);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'headCalls', 'I'), 2);
  assert.equal(jr.getStaticByName('fixtures/mixin/HudMixin', 'lastPartialTicks', 'F'), -2.0);
});
