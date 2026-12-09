// Downloads 1.14.4 Fabric JARs from Modrinth and runs them through the real
// browser mod loader in Node. Usage: node tests/mod-runtime/real-mods.js
const fs = require('fs');
const path = require('path');
const os = require('os');
const { loadRuntime } = require('./harness');

const SLUGS = [
  'sodium', 'lithium', 'entityculling', 'immediatelyfast', 'ferrite-core',
  'threadtweak', 'dynamic-fps', 'cull-fewer-leaves', 'more-culling',
  'better-block-entities', 'ukus-armor-hud', 'betterhurtcam', 'bettershields',
  'totemcounter', 'potioncounter', 'tiertagger', 'nowheel', 'zoomify',
  'why-am-i-on-fire', 'appleskin', 'xaeros-minimap', 'whoami', 'numeral-ping',
  'customhud', 'inventory-hud', 'shulkerboxtooltip', 'gamma-utils',
  'viafabricplus', 'craftpresence', 'fancymenu', 'in-game-account-switcher',
  'no-chat-reports', 'model-gap-fix', 'cubes-without-borders', 'melody',
  'sodium-extra', 'reeses-sodium-options', 'yosbr', 'resource-pack-overrides',
  'fabric-api', 'fabric-language-kotlin', 'architectury-api', 'cloth-config',
  'yacl', 'ukulib', 'unilib', 'konkrete', 'iris', 'modmenu'
];

const dir = path.join(os.tmpdir(), 'updraft-real-mods');

async function fetchJson(url) {
  const response = await fetch(url, { headers: { 'User-Agent': 'UpdraftClient-audit/1.0' } });
  if (!response.ok) throw new Error('HTTP ' + response.status);
  return response.json();
}

async function download(slug) {
  const url = 'https://api.modrinth.com/v2/project/' + encodeURIComponent(slug) +
    '/version?game_versions=' + encodeURIComponent('["1.14.4"]') +
    '&loaders=' + encodeURIComponent('["fabric"]');
  const versions = await fetchJson(url);
  if (!Array.isArray(versions) || versions.length === 0) return { slug, status: 'no-1.14.4-fabric' };
  const version = versions[0];
  const file = (version.files || []).find((entry) => entry.primary) || version.files[0];
  if (!file) return { slug, status: 'no-file' };
  const response = await fetch(file.url, { headers: { 'User-Agent': 'UpdraftClient-audit/1.0' } });
  if (!response.ok) return { slug, status: 'download-failed', error: 'HTTP ' + response.status };
  const bytes = new Uint8Array(await response.arrayBuffer());
  const target = path.join(dir, slug + '.jar');
  fs.writeFileSync(target, bytes);
  return { slug, status: 'downloaded', file: target, version: version.version_number, size: bytes.length };
}

async function main() {
  fs.mkdirSync(dir, { recursive: true });
  const results = [];
  for (const slug of SLUGS) {
    try {
      process.stdout.write('fetch ' + slug + ' ... ');
      const result = await download(slug);
      console.log(result.status);
      results.push(result);
    } catch (error) {
      console.log('error: ' + error.message);
      results.push({ slug, status: 'error', error: error.message });
    }
  }

  const { runtime } = loadRuntime();
  const logs = [];
  const loader = runtime.createModLoader({
    log: (message) => logs.push(String(message)),
    minecraftVersion: '1.14.4'
  });
  // Give mods the same read-only client snapshot the browser provides.
  const inventory = Array.from({ length: 41 }, () => ({ empty: true, count: 0, name: '' }));
  inventory[0] = { empty: false, count: 64, name: 'Oak Planks', damage: 0, maxDamage: 0 };
  inventory[36] = { empty: false, count: 1, name: 'Diamond Helmet', damage: 10, maxDamage: 363, damageable: true, damaged: true };
  inventory[40] = { empty: false, count: 1, name: 'Shield', damage: 0, maxDamage: 336, damageable: true, damaged: false };
  loader.setClientSnapshot({
    playerName: 'UpdraftTest', health: 20, foodLevel: 20, saturation: 5, inWorld: true,
    selectedSlot: 0, inventory,
    options: { fov: 70, gamma: 1, renderDistanceChunks: 8, framerateLimit: 120, guiScale: 2,
      hideGUI: false, showDebugInfo: false, vsync: true, viewBobbing: true },
    controller: { available: true, creative: false, notCreative: true, survivalOrAdventure: true,
      shouldDrawHUD: true, blockReachDistance: 4.5 }
  });

  const loaded = [];
  for (const result of results) {
    if (result.status !== 'downloaded') continue;
    try {
      const jar = new Uint8Array(fs.readFileSync(result.file));
      const mod = await loader.addJar(jar);
      loaded.push({ slug: result.slug, id: mod.id, addStatus: mod.status, error: mod.error || null });
    } catch (error) {
      loaded.push({ slug: result.slug, addStatus: 'rejected', error: error.message });
    }
  }

  let initialized = [];
  try {
    initialized = await loader.initialize();
  } catch (error) {
    initialized = [{ status: 'initialize-failed', error: error.message }];
  }

  const report = {
    downloaded: results.filter((entry) => entry.status === 'downloaded').length,
    unavailable: results.filter((entry) => entry.status !== 'downloaded'),
    addResults: loaded,
    mods: initialized.map((mod) => ({
      id: mod.id,
      status: mod.status,
      error: mod.error || null
    })),
    crashes: loader.getCrashes()
  };
  const out = path.join(dir, 'report.json');
  fs.writeFileSync(out, JSON.stringify(report, null, 2));
  console.log('\nreport: ' + out);
  console.log('downloaded=' + report.downloaded + ' mods=' + report.mods.length +
    ' initialized=' + report.mods.filter((mod) => mod.status === 'initialized').length +
    ' crashed=' + report.mods.filter((mod) => mod.status === 'crashed').length);
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
