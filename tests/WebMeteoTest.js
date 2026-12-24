/*
 * Open-Meteo over plain http (getMeteo in web/data.js): only on the TVs with old certificate stores (Tizen 2, webOS 1
 * to 3). Anywhere else a failed https request is an error, and nothing goes in the clear. Run by tools/test-web.sh.
 */
'use strict';
var fs = require('fs'), path = require('path'), vm = require('vm');

var TVS = {
  'a new LG': {webos: true, agent: 'Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36 Chrome/108.0', memory: 2},
  'webOS 4': {webos: true, agent: 'Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36 Chrome/53.0'},
  'webOS 3': {webos: true, agent: 'Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36 Chrome/38.0'},
  'webOS 2': {webos: true, agent: 'Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/538.2 (KHTML, like Gecko) Large Screen WebAppManager Safari/538.2'},
  'a new Samsung': {agent: 'Mozilla/5.0 (SMART-TV; Linux; Tizen 9.0) AppleWebKit/537.36 Chrome/120.0', memory: 2},
  'Tizen 2.4': {agent: 'Mozilla/5.0 (SMART-TV; Linux; Tizen 2.4.0) AppleWebKit/538.1'}
};

/**
 * web/tv.js and web/data.js on a TV, searching a city: https answers as `https` says ('error', or a status, 0 too) and
 * http answers 200.
 */
function search(name, https, seen) {
  var tv = TVS[name], asked = [], reported;
  function XHR() {}
  XHR.prototype.open = function (method, url) { this.url = url; };
  XHR.prototype.setRequestHeader = function () {};
  XHR.prototype.send = function () {
    asked.push(this.url.split(':')[0]);
    var secure = this.url.indexOf('https:') === 0;
    if (secure && https === 'error') { this.onerror(); return; }
    this.readyState = 4;
    this.status = secure ? https : 200;
    this.responseText = '{"results": []}';
    this.onreadystatechange();
  };
  var window = {CONFIG: {}};
  if (tv.webos) window.PalmServiceBridge = function () {};
  else window.tizen = {application: {}};
  var sandbox = {
    window: window,
    navigator: {userAgent: tv.agent, language: 'en-US', deviceMemory: tv.memory},
    document: {documentElement: {className: ''}, hidden: false},
    localStorage: {getItem: function () { return null; }, setItem: function () {}},
    I18N: {lang: 'en'},
    setTimeout: function () {}, clearTimeout: function () {}, setInterval: function () { return 0; }, clearInterval: function () {},
    XMLHttpRequest: XHR
  };
  ['tv.js', 'data.js'].forEach(function (file) {
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, '..', 'web', file), 'utf8'), sandbox, {filename: 'web/' + file});
  });
  if (seen) seen(sandbox.TV);
  sandbox.Data.findCity('Lisbon', function (err) { reported = err ? err.message : 'ok'; });
  return asked.join() + ' ' + reported;
}

var failures = 0;
function expect(actual, want, label) {
  if (actual === want) return;
  failures++;
  console.error('FAIL ' + label + ': got ' + JSON.stringify(actual) + ', want ' + JSON.stringify(want));
}

['a new LG', 'a new Samsung', 'webOS 4'].forEach(function (name) {
  expect(search(name, 'error'), 'https no connection', name + ': a network error stays on https');
  expect(search(name, 0), 'https HTTP 0', name + ': status 0 stays on https');
});
['Tizen 2.4', 'webOS 3', 'webOS 2'].forEach(function (name) {
  expect(search(name, 'error'), 'https,http ok', name + ': a certificate it does not trust goes to http');
  expect(search(name, 0), 'https,http ok', name + ': status 0 goes to http');
});
Object.keys(TVS).forEach(function (name) {
  expect(search(name, 200, function (tv) {
    expect(!!tv.oldRoots, name === 'Tizen 2.4', name + ': oldRoots only on Tizen 2');
  }), 'https ok', name + ': https answered, no http');
  expect(search(name, 500), 'https HTTP 500', name + ': HTTP 500 is not retried');
});

if (failures) process.exit(1);
console.log('WebMeteoTest: all checks passed.');
