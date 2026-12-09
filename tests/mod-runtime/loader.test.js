const test = require('node:test');
const assert = require('node:assert/strict');
const { loadRuntime } = require('./harness');
const { readClass } = require('./fixtures');
const { buildZip } = require('./zip-builder');

function meta(id, extra = {}) {
  return { schemaVersion: 1, id, version: '1.0.0', name: id, ...extra };
}

function classEntry(className) {
  return {
    name: className.replace(/\./g, '/') + '.class',
    data: Buffer.from(readClass(className))
  };
}

// `classes` maps a fixture source class name to the class-file names to add.
function makeJar(options) {
  const entries = [];
  if (options.metadata !== undefined) {
    entries.push({ name: 'fabric.mod.json', data: JSON.stringify(options.metadata) });
  }
  for (const className of options.classes || []) entries.push(classEntry(className));
  return buildZip(entries);
}

function makeLoader(options = {}) {
  const { runtime } = loadRuntime();
  const logs = [];
  const loader = runtime.createModLoader({
    log: (message) => logs.push(String(message)),
    ...options
  });
  return { runtime, loader, logs };
}

function orderLog(loader) {
  return loader.javaRuntime.getStaticByName('fixtures/loader/OrderLog', 'log', 'Ljava/lang/String;');
}

test.describe('mod loader version ranges', () => {
  test('compares and matches Fabric version ranges', () => {
    const { runtime } = loadRuntime();
    assert.equal(runtime.compareVersions('1.2.3', '1.2.4'), -1);
    assert.equal(runtime.compareVersions('1.10', '1.9'), 1);
    assert.equal(runtime.compareVersions('1.0.0', '1.0'), 0);

    assert.equal(runtime.satisfiesVersion('1.2.3', '>=1.2.0'), true);
    assert.equal(runtime.satisfiesVersion('1.2.3', '>=1.3.0'), false);
    assert.equal(runtime.satisfiesVersion('1.2.3', '[1.0.0,2.0.0)'), true);
    assert.equal(runtime.satisfiesVersion('2.0.0', '[1.0.0,2.0.0)'), false);
    assert.equal(runtime.satisfiesVersion('1.2.3', '^1.2.0'), true);
    assert.equal(runtime.satisfiesVersion('2.0.0', '^1.2.0'), false);
    assert.equal(runtime.satisfiesVersion('1.2.9', '~1.2.0'), true);
    assert.equal(runtime.satisfiesVersion('1.3.0', '~1.2.0'), false);
    assert.equal(runtime.satisfiesVersion('1.4.5', '>=1.0 <2.0'), true);
    assert.equal(runtime.satisfiesVersion('3.0.0', '>=1.0 <2.0'), false);
    assert.equal(runtime.satisfiesVersion('1.2.3', '1.2.*'), true);
    assert.equal(runtime.satisfiesVersion('9.9.9', '*'), true);
    assert.equal(runtime.satisfiesVersion('1.2.3', ['9.0.0', '1.x']), true);
  });
});

test.describe('mod loader JAR handling', () => {
  test('loads classes and runs a main entrypoint', async () => {
    const { loader, logs } = makeLoader();
    const mod = await loader.addJar(makeJar({
      metadata: meta('alpha', { entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));
    assert.equal(mod.status, 'loaded');
    assert.equal(mod.classCount, 2);

    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'initialized');
    assert.equal(mods[0].entrypoints.length, 1);
    assert.equal(mods[0].entrypoints[0].key, 'main');
    assert.equal(mods[0].entrypoints[0].value, 'fixtures.loader.AlphaMod');
    assert.equal(orderLog(loader), 'alpha;');
    assert.ok(logs.some((line) => line.includes('alpha initialized')));
  });

  test('initialization is idempotent and rejects installs after it starts', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('alpha', { entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));

    const firstRun = loader.initialize();
    const concurrentRun = loader.initialize();
    assert.strictEqual(concurrentRun, firstRun);

    const firstResult = await firstRun;
    const secondResult = await loader.initialize();
    assert.strictEqual(secondResult, firstResult);
    assert.equal(loader.lifecycle, 'initialized');
    assert.equal(orderLog(loader), 'alpha;');

    await assert.rejects(
      loader.addJar(makeJar({ metadata: meta('late') })),
      /Cannot add JARs after initialization has started/
    );
  });

  test('runs client entrypoints in a client environment', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('clientmod', { entrypoints: { client: ['fixtures.loader.ClientMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.ClientMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'initialized');
    assert.equal(mods[0].entrypoints.length, 1);
    assert.equal(mods[0].entrypoints[0].key, 'client');
    assert.equal(mods[0].entrypoints[0].value, 'fixtures.loader.ClientMod');
    assert.equal(orderLog(loader), 'client;');
  });

  test('orders mods by their dependencies', async () => {
    const { loader } = makeLoader();
    // Beta is added first, so it would run first without dependency ordering.
    await loader.addJar(makeJar({
      metadata: meta('beta', {
        depends: { alpha: '>=1.0.0' },
        entrypoints: { main: ['fixtures.loader.BetaMod'] }
      }),
      classes: ['fixtures.loader.BetaMod']
    }));
    await loader.addJar(makeJar({
      metadata: meta('alpha', { entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'alpha').status, 'initialized');
    assert.equal(mods.find((mod) => mod.id === 'beta').status, 'initialized');
    assert.equal(orderLog(loader), 'alpha;beta;');
  });

  test('isolates a crashing mod from healthy mods', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('alpha', { entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));
    await loader.addJar(makeJar({
      metadata: meta('broken', { entrypoints: { main: ['fixtures.loader.BrokenMod'] } }),
      classes: ['fixtures.loader.BrokenMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'alpha').status, 'initialized');
    const broken = mods.find((mod) => mod.id === 'broken');
    assert.equal(broken.status, 'crashed');
    assert.match(broken.error, /IllegalStateException/);
    assert.equal(loader.getCrashes().length, 1);
    assert.equal(loader.getCrashes()[0].mod, 'broken');
  });

  test('reports missing and unsatisfied dependencies without running the mod', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('alpha', { entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));
    await loader.addJar(makeJar({
      metadata: meta('needsmissing', { depends: { absentmod: '*' } })
    }));
    await loader.addJar(makeJar({
      metadata: meta('needsnewer', { depends: { alpha: '>=2.0.0' }, entrypoints: { main: ['fixtures.loader.BetaMod'] } }),
      classes: ['fixtures.loader.BetaMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'needsmissing').status, 'missing_dependency');
    assert.equal(mods.find((mod) => mod.id === 'needsnewer').status, 'missing_dependency');
    assert.equal(mods.find((mod) => mod.id === 'needsnewer').entrypoints.length, 0);
    assert.equal(orderLog(loader), 'alpha;');
  });

  test('does not initialize dependants when a required mod crashes', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('broken', { entrypoints: { main: ['fixtures.loader.BrokenMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.BrokenMod']
    }));
    await loader.addJar(makeJar({
      metadata: meta('dependent', {
        depends: { broken: '*' },
        entrypoints: { main: ['fixtures.loader.AlphaMod'] }
      }),
      classes: ['fixtures.loader.AlphaMod']
    }));

    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'broken').status, 'crashed');
    const dependent = mods.find((mod) => mod.id === 'dependent');
    assert.equal(dependent.status, 'dependency_failed');
    assert.match(dependent.error, /Dependency broken did not initialize/);
    assert.equal(orderLog(loader), 'broken;');
  });

  test('detects dependency cycles instead of recursing forever', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('cyclea', { depends: { cycleb: '*' } }),
      classes: ['fixtures.loader.OrderLog']
    }));
    await loader.addJar(makeJar({
      metadata: meta('cycleb', { depends: { cyclea: '*' } }),
      classes: ['fixtures.loader.AlphaMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'cyclea').status, 'dependency_cycle');
    assert.equal(mods.find((mod) => mod.id === 'cycleb').status, 'dependency_cycle');
  });

  test('skips client-only mods in a server environment', async () => {
    const { loader } = makeLoader({ environment: 'server' });
    const skipped = await loader.addJar(makeJar({
      metadata: meta('clientonly', {
        environment: 'client',
        entrypoints: { main: ['fixtures.loader.AlphaMod'] }
      }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));

    assert.equal(skipped.status, 'skipped_environment');
    assert.equal(skipped.error, 'This mod is client-only');
    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'skipped_environment');
    assert.equal(loader.javaRuntime.classes['fixtures/loader/OrderLog'], undefined);
  });

  test('exposes Minecraft 1.14.4 inherited player API and read-only entity fields', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  loader.setClientSnapshot({
    playerName: 'UpdraftTester',
    health: 17.5,
    x: 12.25,
    y: 64,
    z: -8.5,
    yaw: 90,
    onGround: true,
    inWorld: true
  });

  const minecraft = jr.invokeStaticByName(
    'net/minecraft/client/Minecraft',
    'getInstance',
    '()Lnet/minecraft/client/Minecraft;',
    []
  );
  assert.ok(minecraft);
  const player = jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  assert.ok(player);

  const nameComponent = jr.invokeVirtualByName(
    player,
    'getName',
    '()Lnet/minecraft/util/text/ITextComponent;',
    []
  );
  assert.equal(jr.invokeVirtualByName(nameComponent, 'getString', '()Ljava/lang/String;', []), 'UpdraftTester');
  assert.equal(jr.invokeVirtualByName(player, 'getHealth', '()F', []), 17.5);
  const entityClass = jr.classInfo('net/minecraft/entity/Entity');
  assert.equal(jr.getInstanceField(player, 'posX', 'D', entityClass), 12.25);
  assert.equal(jr.getInstanceField(player, 'posY', 'D', entityClass), 64);
  assert.equal(jr.getInstanceField(player, 'posZ', 'D', entityClass), -8.5);
  assert.equal(jr.getInstanceField(player, 'rotationYaw', 'F', entityClass), 90);
  assert.equal(jr.getInstanceField(player, 'onGround', 'Z', entityClass), true);

  assert.throws(() => jr.putInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    null,
    jr.classInfo('net/minecraft/client/Minecraft')
  ), /Cannot write host field player/);

  loader.setClientSnapshot(null);
  assert.equal(jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  ), null);
});

test('dispatches a real Java mod LivingEntity jump callback and honors cancellation', async () => {
  const { loader } = makeLoader();
  await loader.addJar(makeJar({
    metadata: meta('jump-hook-test', {
      entrypoints: { client: ['fixtures.fabric.JumpMod'] }
    }),
    classes: [
      'fixtures.fabric.JumpMod',
      'fixtures.fabric.JumpCounter'
    ]
  }));

  const mods = await loader.initialize();
  assert.equal(mods[0].status, 'initialized', mods[0].error);
  const allowed = loader.dispatchLivingEntityJump({
    entityId: 42,
    position: { x: 12.5, y: 64, z: -3.25 },
    yaw: 90,
    sprinting: true
  });
  assert.equal(loader.javaRuntime.getStaticByName(
    'fixtures/fabric/JumpCounter', 'calls', 'I'
  ), 1, 'the Java callback must execute');
  assert.equal(allowed, false, 'the Java callback must be able to cancel the jump');
  assert.equal(loader.javaRuntime.getStaticByName(
    'fixtures/fabric/JumpCounter', 'lastEntityId', 'I'
  ), 42);
  assert.equal(loader.javaRuntime.getStaticByName(
    'fixtures/fabric/JumpCounter', 'lastX', 'D'
  ), 12.5);
  assert.equal(loader.javaRuntime.getStaticByName(
    'fixtures/fabric/JumpCounter', 'lastSprinting', 'Z'
  ), true);
});

test('exposes player hunger, saturation and client-world state', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  loader.setClientSnapshot({
    playerName: 'HungryTester',
    health: 18,
    foodLevel: 14,
    saturation: 6.5,
    inWorld: true
  });

  const minecraft = jr.invokeStaticByName(
    'net/minecraft/client/Minecraft',
    'getInstance',
    '()Lnet/minecraft/client/Minecraft;',
    []
  );
  const player = jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  const foodStats = jr.invokeVirtualByName(
    player,
    'getFoodStats',
    '()Lnet/minecraft/util/FoodStats;',
    []
  );
  assert.equal(jr.invokeVirtualByName(foodStats, 'getFoodLevel', '()I', []), 14);
  assert.equal(jr.invokeVirtualByName(foodStats, 'getSaturationLevel', '()F', []), 6.5);
  assert.equal(jr.invokeVirtualByName(player, 'isAlive', '()Z', []), true);

  const world = jr.getInstanceField(
    minecraft,
    'world',
    'Lnet/minecraft/client/world/ClientWorld;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  assert.ok(world);
  assert.equal(jr.invokeVirtualByName(world, 'isRemote', '()Z', []), true);
  assert.equal(jr.getInstanceField(
    world,
    'isRemote',
    'Z',
    jr.classInfo('net/minecraft/world/World')
  ), true);

  loader.setClientSnapshot({ playerName: 'HungryTester', health: 0, foodLevel: 0, inWorld: true });
  assert.equal(jr.invokeVirtualByName(player, 'isAlive', '()Z', []), false);
});

test('exposes selected inventory item and read-only player abilities', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  loader.setClientSnapshot({
    playerName: 'InventoryTester',
    health: 20,
    selectedSlot: 2,
    heldItemName: 'Diamond Sword',
    heldItemCount: 1,
    sprinting: true,
    sneaking: false,
    abilities: {
      disableDamage: false,
      isFlying: true,
      allowFlying: true,
      isCreativeMode: false,
      allowEdit: true
    },
    inWorld: true
  });

  const minecraft = jr.invokeStaticByName(
    'net/minecraft/client/Minecraft',
    'getInstance',
    '()Lnet/minecraft/client/Minecraft;',
    []
  );
  const player = jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  const inventory = jr.getInstanceField(
    player,
    'inventory',
    'Lnet/minecraft/entity/player/PlayerInventory;',
    jr.classInfo('net/minecraft/entity/player/PlayerEntity')
  );
  assert.equal(jr.getInstanceField(
    inventory,
    'currentItem',
    'I',
    jr.classInfo('net/minecraft/entity/player/PlayerInventory')
  ), 2);

  const stack = jr.invokeVirtualByName(
    inventory,
    'getStackInSlot',
    '(I)Lnet/minecraft/item/ItemStack;',
    [2]
  );
  assert.equal(jr.invokeVirtualByName(stack, 'getCount', '()I', []), 1);
  const displayName = jr.invokeVirtualByName(
    stack,
    'getDisplayName',
    '()Lnet/minecraft/util/text/ITextComponent;',
    []
  );
  assert.equal(jr.invokeVirtualByName(displayName, 'getString', '()Ljava/lang/String;', []), 'Diamond Sword');
  assert.equal(jr.invokeVirtualByName(stack, 'isEmpty', '()Z', []), false);

  const abilities = jr.getInstanceField(
    player,
    'abilities',
    'Lnet/minecraft/entity/player/PlayerAbilities;',
    jr.classInfo('net/minecraft/entity/player/PlayerEntity')
  );
  const abilitiesClass = jr.classInfo('net/minecraft/entity/player/PlayerAbilities');
  assert.equal(jr.getInstanceField(abilities, 'isFlying', 'Z', abilitiesClass), true);
  assert.equal(jr.getInstanceField(abilities, 'allowFlying', 'Z', abilitiesClass), true);
  assert.equal(jr.getInstanceField(abilities, 'isCreativeMode', 'Z', abilitiesClass), false);
  assert.equal(jr.invokeVirtualByName(player, 'isSprinting', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(player, 'isSneaking', '()Z', []), false);

  const otherSlot = jr.invokeVirtualByName(
    inventory,
    'getStackInSlot',
    '(I)Lnet/minecraft/item/ItemStack;',
    [3]
  );
  assert.equal(jr.invokeVirtualByName(otherSlot, 'isEmpty', '()Z', []), true);
});

test('exposes all 41 inventory slots with independent item stacks', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  const inventorySnapshot = Array.from({ length: 41 }, () => ({ empty: true, count: 0, name: '' }));
  inventorySnapshot[0] = { empty: false, count: 64, name: 'Oak Planks' };
  inventorySnapshot[9] = { empty: false, count: 12, name: 'Golden Apple' };
  inventorySnapshot[36] = { empty: false, count: 1, name: 'Diamond Helmet' };
  inventorySnapshot[40] = { empty: false, count: 1, name: 'Shield' };
  loader.setClientSnapshot({
    playerName: 'FullInventoryTester',
    health: 20,
    selectedSlot: 0,
    inventory: inventorySnapshot,
    inWorld: true
  });

  const minecraft = jr.invokeStaticByName(
    'net/minecraft/client/Minecraft',
    'getInstance',
    '()Lnet/minecraft/client/Minecraft;',
    []
  );
  const player = jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  const inventory = jr.getInstanceField(
    player,
    'inventory',
    'Lnet/minecraft/entity/player/PlayerInventory;',
    jr.classInfo('net/minecraft/entity/player/PlayerEntity')
  );

  function readSlot(index) {
    return jr.invokeVirtualByName(inventory, 'getStackInSlot',
      '(I)Lnet/minecraft/item/ItemStack;', [index]);
  }
  function readName(stack) {
    const component = jr.invokeVirtualByName(stack, 'getDisplayName',
      '()Lnet/minecraft/util/text/ITextComponent;', []);
    return jr.invokeVirtualByName(component, 'getString', '()Ljava/lang/String;', []);
  }

  assert.equal(jr.invokeVirtualByName(inventory, 'getSizeInventory', '()I', []), 41);
  const currentItem = jr.invokeVirtualByName(inventory, 'getCurrentItem',
    '()Lnet/minecraft/item/ItemStack;', []);
  assert.equal(jr.invokeVirtualByName(currentItem, 'getCount', '()I', []), 64);

  const mainSlot = readSlot(0);
  assert.equal(jr.invokeVirtualByName(mainSlot, 'getCount', '()I', []), 64);
  assert.equal(readName(mainSlot), 'Oak Planks');

  const mainInventorySlot = readSlot(9);
  assert.equal(jr.invokeVirtualByName(mainInventorySlot, 'getCount', '()I', []), 12);
  assert.equal(readName(mainInventorySlot), 'Golden Apple');

  const armorSlot = readSlot(36);
  assert.equal(jr.invokeVirtualByName(armorSlot, 'getCount', '()I', []), 1);
  assert.equal(readName(armorSlot), 'Diamond Helmet');

  const offhandSlot = readSlot(40);
  assert.equal(jr.invokeVirtualByName(offhandSlot, 'getCount', '()I', []), 1);
  assert.equal(readName(offhandSlot), 'Shield');

  assert.equal(jr.invokeVirtualByName(readSlot(41), 'isEmpty', '()Z', []), true);
});

test('exposes read-only GameSettings and player controller state', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  loader.setClientSnapshot({
    playerName: 'SettingsTester',
    health: 20,
    inWorld: true,
    options: {
      fov: 92,
      gamma: 0.75,
      renderDistanceChunks: 12,
      framerateLimit: 144,
      guiScale: 2,
      thirdPersonView: 1,
      hideGUI: true,
      showDebugInfo: false,
      vsync: false,
      fullscreen: true,
      viewBobbing: false,
      fancyGraphics: true,
      pauseOnLostFocus: false,
      autoJump: false,
      smoothCamera: true,
      toggleSprintActive: true,
      toggleSneakActive: false,
      controller: {
        available: true,
        creative: false,
        spectator: false,
        notCreative: true,
        survivalOrAdventure: true,
        shouldDrawHUD: true,
        extendedReach: false,
        hittingBlock: true,
        blockReachDistance: 4.5
      }
    }
  });

  const minecraft = jr.invokeStaticByName('net/minecraft/client/Minecraft',
    'getInstance', '()Lnet/minecraft/client/Minecraft;', []);
  const settings = jr.getInstanceField(minecraft, 'gameSettings',
    'Lnet/minecraft/client/GameSettings;', jr.classInfo('net/minecraft/client/Minecraft'));
  const settingsClass = jr.classInfo('net/minecraft/client/GameSettings');
  assert.equal(jr.getInstanceField(settings, 'fov', 'D', settingsClass), 92);
  assert.equal(jr.getInstanceField(settings, 'gamma', 'D', settingsClass), 0.75);
  assert.equal(jr.getInstanceField(settings, 'renderDistanceChunks', 'I', settingsClass), 12);
  assert.equal(jr.getInstanceField(settings, 'framerateLimit', 'I', settingsClass), 144);
  assert.equal(jr.getInstanceField(settings, 'guiScale', 'I', settingsClass), 2);
  assert.equal(jr.getInstanceField(settings, 'thirdPersonView', 'I', settingsClass), 1);
  assert.equal(jr.getInstanceField(settings, 'hideGUI', 'Z', settingsClass), true);
  assert.equal(jr.getInstanceField(settings, 'vsync', 'Z', settingsClass), false);
  assert.throws(() => jr.putInstanceField(settings, 'fov', 'D', 110, settingsClass),
    /Cannot write host field fov/);

  const controller = jr.getInstanceField(minecraft, 'playerController',
    'Lnet/minecraft/client/multiplayer/PlayerController;', jr.classInfo('net/minecraft/client/Minecraft'));
  assert.equal(jr.invokeVirtualByName(controller, 'isInCreativeMode', '()Z', []), false);
  assert.equal(jr.invokeVirtualByName(controller, 'isNotCreative', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(controller, 'gameIsSurvivalOrAdventure', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(controller, 'shouldDrawHUD', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(controller, 'getIsHittingBlock', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(controller, 'getBlockReachDistance', '()F', []), 4.5);
});

test('registers Fabric-style keybindings and tracks held and pressed states', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  const binding = jr.construct(
    'net/minecraft/client/settings/KeyBinding',
    '(Ljava/lang/String;ILjava/lang/String;)V',
    ['key.updraft.open_menu', 75, 'category.updraft']
  );
  const registered = jr.invokeStaticByName(
    'net/fabricmc/fabric/api/client/keybinding/v1/KeyBindingHelper',
    'registerKeyBinding',
    '(Lnet/minecraft/client/settings/KeyBinding;)Lnet/minecraft/client/settings/KeyBinding;',
    [binding]
  );
  assert.equal(registered, binding);
  assert.equal(jr.invokeVirtualByName(binding, 'getKeyDescription', '()Ljava/lang/String;', []),
    'key.updraft.open_menu');
  assert.equal(jr.invokeVirtualByName(binding, 'getKeyCategory', '()Ljava/lang/String;', []),
    'category.updraft');

  loader.setKeyState(75, true, false);
  assert.equal(jr.invokeVirtualByName(binding, 'isKeyDown', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(binding, 'isPressed', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(binding, 'isPressed', '()Z', []), false);

  loader.setKeyState(75, true, true);
  assert.equal(jr.invokeVirtualByName(binding, 'isPressed', '()Z', []), false);
  loader.setKeyState(75, false, false);
  assert.equal(jr.invokeVirtualByName(binding, 'isKeyDown', '()Z', []), false);

  loader.setKeyState(75, true, false);
  loader.clearKeyStates();
  assert.equal(jr.invokeVirtualByName(binding, 'isKeyDown', '()Z', []), false);
  assert.equal(jr.invokeVirtualByName(binding, 'isPressed', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(binding, 'isPressed', '()Z', []), false);
});

test('registers and dispatches Fabric END_CLIENT_TICK callbacks', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('tickmod', {
        entrypoints: { client: ['fixtures.fabric.FabricTickMod'] }
      }),
      classes: ['fixtures.fabric.FabricTickMod', 'fixtures.fabric.TickCounter']
    }));

    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'initialized');
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'startTicks', 'I'), 0);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'endTicks', 'I'), 0);

    assert.equal(loader.dispatchClientTick('start'), 1);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'startTicks', 'I'), 1);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'endTicks', 'I'), 0);

    assert.equal(loader.dispatchClientTick('end'), 1);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'startTicks', 'I'), 1);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'endTicks', 'I'), 1);

    loader.dispatchClientTick('start');
    loader.dispatchClientTick('end');
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'startTicks', 'I'), 2);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/fabric/TickCounter', 'endTicks', 'I'), 2);
  });

test('exposes Fabric loader metadata, identifiers, item registry and HUD events', async () => {
  const { loader } = makeLoader({ minecraftVersion: '1.14.4', loaderVersion: '0.15.2' });
  await loader.addJar(makeJar({
    metadata: meta('fabric-api-test', {
      entrypoints: { client: ['fixtures.fabric.FabricApiMod'] }
    }),
    classes: ['fixtures.fabric.FabricApiMod', 'fixtures.fabric.FabricApiCounter']
  }));

  const mods = await loader.initialize();
  assert.equal(mods[0].status, 'initialized', mods[0].error);

  const jr = loader.javaRuntime;
  assert.equal(Boolean(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'loaderSeen', 'Z')), true);
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'gameVersion', 'Ljava/lang/String;'), '1.14.4');
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'loaderVersion', 'Ljava/lang/String;'), '0.15.2');
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'modCount', 'I'), 3);
  assert.equal(Boolean(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'registered', 'Z')), true);
  assert.equal(Boolean(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'registryRoundTrip', 'Z')), true);
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'hudTicks', 'I'), 0);

  assert.equal(loader.dispatchHudRender(0.5), 1);
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'hudTicks', 'I'), 1);
  assert.equal(loader.dispatchHudRender(1), 1);
  assert.equal(jr.getStaticByName('fixtures/fabric/FabricApiCounter', 'hudTicks', 'I'), 2);
});

test('isolates a crashing HUD callback from healthy listeners', async () => {
  const { loader } = makeLoader();
  await loader.addJar(makeJar({
    metadata: meta('hud-crash', {
      entrypoints: { client: ['fixtures.fabric.FabricHudCrashMod'] }
    }),
    classes: ['fixtures.fabric.FabricHudCrashMod']
  }));
  await loader.addJar(makeJar({
    metadata: meta('hud-healthy', {
      entrypoints: { client: ['fixtures.fabric.FabricApiMod'] }
    }),
    classes: ['fixtures.fabric.FabricApiMod', 'fixtures.fabric.FabricApiCounter']
  }));

  const mods = await loader.initialize();
  assert.equal(mods.find((mod) => mod.id === 'hud-crash').status, 'initialized');
  assert.equal(mods.find((mod) => mod.id === 'hud-healthy').status, 'initialized');

  assert.equal(loader.dispatchHudRender(0.25), 1);
  assert.equal(loader.javaRuntime.getStaticByName(
    'fixtures/fabric/FabricApiCounter', 'hudTicks', 'I'), 1);
  assert.equal(loader.getCrashes().length, 1);
  assert.equal(loader.getCrashes()[0].mod, 'hud-crash');
  assert.match(loader.getCrashes()[0].error, /hud callback failed/);
});

test('exposes Fabric loader metadata and an isolated config filesystem', () => {
  const { loader } = makeLoader({ minecraftVersion: '1.14.4', loaderVersion: '0.15.2' });
  const jr = loader.javaRuntime;
  const fabricLoader = jr.invokeStaticByName(
    'net/fabricmc/loader/api/FabricLoader', 'getInstance',
    '()Lnet/fabricmc/loader/api/FabricLoader;', []);

  assert.equal(jr.invokeVirtualByName(fabricLoader, 'isModLoaded',
    '(Ljava/lang/String;)Z', ['minecraft']), true);
  assert.equal(jr.invokeVirtualByName(fabricLoader, 'isModLoaded',
    '(Ljava/lang/String;)Z', ['absentmod']), false);

  const missing = jr.invokeVirtualByName(fabricLoader, 'getModContainer',
    '(Ljava/lang/String;)Ljava/util/Optional;', ['absentmod']);
  assert.equal(jr.invokeVirtualByName(missing, 'isPresent', '()Z', []), false);

  const configDir = jr.invokeVirtualByName(fabricLoader, 'getConfigDir',
    '()Ljava/nio/file/Path;', []);
  assert.equal(jr.invokeVirtualByName(configDir, 'toString', '()Ljava/lang/String;', []), '/config');
  const configFile = jr.invokeVirtualByName(configDir, 'resolve',
    '(Ljava/lang/String;)Ljava/nio/file/Path;', ['settings.json']);
  assert.equal(jr.invokeVirtualByName(configFile, 'toString', '()Ljava/lang/String;', []),
    '/config/settings.json');

  const filesClass = 'java/nio/file/Files';
  assert.equal(jr.invokeStaticByName(filesClass, 'exists',
    '(Ljava/nio/file/Path;)Z', [configFile]), false);
  jr.invokeStaticByName(filesClass, 'writeString',
    '(Ljava/nio/file/Path;Ljava/lang/CharSequence;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;',
    [configFile, '{"enabled":true}', null]);
  assert.equal(jr.invokeStaticByName(filesClass, 'exists',
    '(Ljava/nio/file/Path;)Z', [configFile]), true);
  assert.equal(jr.invokeStaticByName(filesClass, 'readString',
    '(Ljava/nio/file/Path;)Ljava/lang/String;', [configFile]), '{"enabled":true}');
  assert.equal(jr.invokeStaticByName(filesClass, 'size',
    '(Ljava/nio/file/Path;)J', [configFile]), 16n);
});

  test('honours Fabric breaks declarations', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('legacy_api', { version: '1.4.0' })
    }));
    await loader.addJar(makeJar({
      metadata: meta('new_client', { breaks: { legacy_api: '>=1.3.0 <2.0.0' } })
    }));

    const mods = await loader.initialize();
    const newer = mods.find((mod) => mod.id === 'new_client');
    assert.equal(newer.status, 'breaks_dependency');
    assert.match(newer.error, /Breaks loaded mod legacy_api/);
  });

  test('skips server-only mods on the client and unsupported adapters crash', async () => {
    const { loader } = makeLoader();
    const skipped = await loader.addJar(makeJar({
      metadata: meta('serveronly', { environment: 'server', entrypoints: { main: ['fixtures.loader.AlphaMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    }));
    assert.equal(skipped.status, 'skipped_environment');

    await loader.addJar(makeJar({
      metadata: meta('kotlinmod', {
        entrypoints: { main: [{ value: 'fixtures.loader.ClientMod', adapter: 'kotlin' }] }
      }),
      classes: ['fixtures.loader.ClientMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods.find((mod) => mod.id === 'serveronly').status, 'skipped_environment');
    const kotlin = mods.find((mod) => mod.id === 'kotlinmod');
    assert.equal(kotlin.status, 'crashed');
    assert.match(kotlin.error, /Unsupported entrypoint adapter: kotlin/);
  });

  test('rejects duplicate ids, duplicate classes and malformed archives', async () => {
    const { loader } = makeLoader();
    const alphaJar = makeJar({
      metadata: meta('alpha'),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.AlphaMod']
    });
    await loader.addJar(alphaJar);
    await assert.rejects(loader.addJar(alphaJar), /already loaded/);

    await assert.rejects(
      loader.addJar(makeJar({ metadata: meta('other'), classes: ['fixtures.loader.AlphaMod'] })),
      /Duplicate class definition/
    );

    await assert.rejects(
      loader.addJar(makeJar({ metadata: undefined, classes: ['fixtures.loader.OrderLog'] })),
      /does not contain a root fabric.mod.json/
    );

    await assert.rejects(
      loader.addJar(new Uint8Array([1, 2, 3, 4])),
      /Invalid JAR/
    );
  });

  test('rejects entrypoints that do not implement the Fabric initializer interface', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('notamod', { entrypoints: { main: ['fixtures.loader.OrderLog'] } }),
      classes: ['fixtures.loader.OrderLog']
    }));
    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'crashed');
    assert.match(mods[0].error, /does not implement net.fabricmc.api.ModInitializer/);
  });

  test('does not accept a matching client method without ClientModInitializer', async () => {
    const { loader } = makeLoader();
    await loader.addJar(makeJar({
      metadata: meta('methodonly', { entrypoints: { client: ['fixtures.loader.MethodOnlyClientMod'] } }),
      classes: ['fixtures.loader.OrderLog', 'fixtures.loader.MethodOnlyClientMod']
    }));
    const mods = await loader.initialize();
    assert.equal(mods[0].status, 'crashed');
    assert.match(mods[0].error, /does not implement net.fabricmc.api.ClientModInitializer/);
    assert.equal(loader.javaRuntime.getStaticByName('fixtures/loader/OrderLog', 'log', 'Ljava/lang/String;'), '');
  });

test('exposes read-only item durability data for armor HUD mods', () => {
  const { loader } = makeLoader();
  const jr = loader.javaRuntime;
  const inventorySnapshot = Array.from({ length: 41 }, () => ({ empty: true, count: 0, name: '' }));
  inventorySnapshot[36] = {
    empty: false, count: 1, name: 'Diamond Helmet',
    damage: 37, maxDamage: 363, damageable: true, damaged: true
  };
  inventorySnapshot[37] = {
    empty: false, count: 1, name: 'Iron Chestplate',
    damage: 0, maxDamage: 240, damageable: true, damaged: false
  };
  inventorySnapshot[38] = {
    empty: false, count: 1, name: 'Golden Leggings',
    damage: 12, maxDamage: 105, damageable: true, damaged: true
  };
  loader.setClientSnapshot({ playerName: 'Armor HUD Test', inventory: inventorySnapshot, selectedSlot: 0 });

  const minecraft = jr.invokeStaticByName(
    'net/minecraft/client/Minecraft',
    'getInstance',
    '()Lnet/minecraft/client/Minecraft;',
    []
  );
  const player = jr.getInstanceField(
    minecraft,
    'player',
    'Lnet/minecraft/client/entity/player/ClientPlayerEntity;',
    jr.classInfo('net/minecraft/client/Minecraft')
  );
  const inventory = jr.getInstanceField(
    player,
    'inventory',
    'Lnet/minecraft/entity/player/PlayerInventory;',
    jr.classInfo('net/minecraft/entity/player/PlayerEntity')
  );
  const helmet = jr.invokeVirtualByName(inventory, 'getStackInSlot',
    '(I)Lnet/minecraft/item/ItemStack;', [36]);
  assert.equal(jr.invokeVirtualByName(helmet, 'getDamage', '()I', []), 37);
  assert.equal(jr.invokeVirtualByName(helmet, 'getMaxDamage', '()I', []), 363);
  assert.equal(jr.invokeVirtualByName(helmet, 'isDamageable', '()Z', []), true);
  assert.equal(jr.invokeVirtualByName(helmet, 'isDamaged', '()Z', []), true);

  const chestplate = jr.invokeVirtualByName(inventory, 'getStackInSlot',
    '(I)Lnet/minecraft/item/ItemStack;', [37]);
  assert.equal(jr.invokeVirtualByName(chestplate, 'getDamage', '()I', []), 0);
  assert.equal(jr.invokeVirtualByName(chestplate, 'isDamaged', '()Z', []), false);

  const empty = jr.invokeVirtualByName(inventory, 'getStackInSlot',
    '(I)Lnet/minecraft/item/ItemStack;', [39]);
  assert.equal(jr.invokeVirtualByName(empty, 'getDamage', '()I', []), 0);
  assert.equal(jr.invokeVirtualByName(empty, 'getMaxDamage', '()I', []), 0);
  assert.equal(jr.invokeVirtualByName(empty, 'isDamageable', '()Z', []), false);
});

});
