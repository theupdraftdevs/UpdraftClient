(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_CONFIG_BYTES = 262144;
  var MAX_CONFIGS_PER_MOD = 64;

  function configPaths(declaration) {
    if (declaration === undefined) return [];
    var values = Array.isArray(declaration) ? declaration : [declaration];
    if (values.length > MAX_CONFIGS_PER_MOD) throw new Error('Mod declares too many Mixin configs');
    return values.map(function (value) {
      var path = typeof value === 'string' ? value :
        (value && typeof value === 'object' && typeof value.config === 'string' ? value.config : null);
      if (!path || path.length > 512 || path.charAt(0) === '/' ||
          path.indexOf('\\') !== -1 || path.split('/').some(function (part) {
            return part === '' || part === '.' || part === '..';
          })) {
        throw new Error('Invalid Mixin config path');
      }
      return path;
    });
  }

  function validateConfig(path, config) {
    if (!config || typeof config !== 'object' || Array.isArray(config)) {
      throw new Error(path + ': Mixin config must be a JSON object');
    }
    if (config.required !== undefined && typeof config.required !== 'boolean') {
      throw new Error(path + ': required must be a boolean');
    }
    if (config.package !== undefined &&
        (typeof config.package !== 'string' || !/^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$/.test(config.package))) {
      throw new Error(path + ': invalid Mixin package');
    }
    if (config.compatibilityLevel !== undefined &&
        !/^JAVA_[0-9]+$/.test(config.compatibilityLevel)) {
      throw new Error(path + ': invalid compatibilityLevel');
    }
    ['mixins', 'client', 'server'].forEach(function (key) {
      if (config[key] === undefined) return;
      if (!Array.isArray(config[key]) || config[key].length > 4096 ||
          !config[key].every(function (name) {
            return typeof name === 'string' && name.length > 0 && name.length <= 512 &&
              name.charAt(0) !== '.' && name.indexOf('..') === -1 &&
              name.indexOf('/') === -1 && name.indexOf('\\') === -1;
          })) {
        throw new Error(path + ': ' + key + ' must be an array of relative class names');
      }
    });
    if (config.refmap !== undefined && (typeof config.refmap !== 'string' || config.refmap.length > 512)) {
      throw new Error(path + ': invalid refmap path');
    }
    if (config.plugin !== undefined && typeof config.plugin !== 'string') {
      throw new Error(path + ': plugin must be a class name');
    }
    var injectors = config.injectors;
    if (injectors !== undefined) {
      if (!injectors || typeof injectors !== 'object' || Array.isArray(injectors)) {
        throw new Error(path + ': injectors must be an object');
      }
      if (injectors.defaultRequire !== undefined &&
          (!Number.isInteger(injectors.defaultRequire) || injectors.defaultRequire < 0)) {
        throw new Error(path + ': injectors.defaultRequire must be a non-negative integer');
      }
    }
    return Object.freeze({
      path: path,
      required: config.required === true,
      minVersion: typeof config.minVersion === 'string' ? config.minVersion : null,
      package: config.package || '',
      compatibilityLevel: config.compatibilityLevel || null,
      mixins: Object.freeze((config.mixins || []).slice()),
      client: Object.freeze((config.client || []).slice()),
      server: Object.freeze((config.server || []).slice()),
      refmap: config.refmap || null,
      plugin: config.plugin || null,
      defaultRequire: injectors && Number.isInteger(injectors.defaultRequire) ?
        injectors.defaultRequire : 0
    });
  }

  runtime.getMixinConfigPaths = configPaths;
  runtime.parseMixinConfig = function (path, source) {
    if (typeof source !== 'string' || source.length > MAX_CONFIG_BYTES) {
      throw new Error(path + ': Mixin config exceeds the 256 KiB limit');
    }
    var parsed;
    try { parsed = JSON.parse(source); }
    catch (error) { throw new Error(path + ': invalid Mixin config JSON: ' + error.message); }
    return validateConfig(path, parsed);
  };
  runtime.loadMixinConfigs = function (zip, declaration, decode, extract) {
    var paths = configPaths(declaration);
    var chain = Promise.resolve([]);
    paths.forEach(function (path) {
      chain = chain.then(function (configs) {
        var matches = zip.entries.filter(function (entry) { return entry.name === path; });
        if (matches.length !== 1) throw new Error(matches.length ?
          'JAR contains duplicate Mixin config: ' + path : 'Missing Mixin config: ' + path);
        if (matches[0].size > MAX_CONFIG_BYTES) throw new Error(path + ': Mixin config exceeds the 256 KiB limit');
        return extract(zip, matches[0]).then(function (buffer) {
          configs.push(runtime.parseMixinConfig(path, decode(buffer, path)));
          return configs;
        });
      });
    });
    return chain.then(function (configs) { return Object.freeze(configs.slice()); });
  };
})();
