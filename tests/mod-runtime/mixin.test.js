const test = require('node:test');
const assert = require('node:assert/strict');
const { loadRuntime } = require('./harness');
const { buildZip } = require('./zip-builder');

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
