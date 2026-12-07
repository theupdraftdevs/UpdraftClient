(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  if (root.updraftModRuntime) return;
var listeners = Object.create(null);
var runtime = {};
runtime.on = function(name, callback) {  if (typeof callback !== 'function') throw new TypeError('Hook callback must be a function');  var list = listeners[name] || (listeners[name] = []);  list.push(callback);  var active = true;  return function() {    if (!active) return;    active = false;    var current = listeners[name];    if (!current) return;    var index = current.indexOf(callback);    if (index !== -1) current.splice(index, 1);    if (current.length === 0) delete listeners[name];  };};
runtime.off = function(name, callback) {  var list = listeners[name];  if (!list) return false;  var index = list.indexOf(callback);  if (index === -1) return false;  list.splice(index, 1);  if (list.length === 0) delete listeners[name];  return true;};
runtime.listenerCount = function(name) {  var list = listeners[name];  return list ? list.length : 0;};
runtime.dispatch = function(name, context) {  var list = listeners[name];  if (!list || list.length === 0) return true;  var snapshot = list.slice();  for (var i = 0; i < snapshot.length; ++i) {    try {      if (snapshot[i](context) === false) return false;    } catch (error) {      if (typeof console !== 'undefined' && console.error) {        console.error('[Updraft Mod Runtime] Hook listener failed:', name, error);      }    }  }  return true;};
  root.__updraftModState = { root: root, listeners: listeners, runtime: runtime };
root.updraftModRuntime = runtime;
})();
