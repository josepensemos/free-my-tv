// The background's layers: the veil that keeps the text readable must lie over the wallpaper and the pick's photo, and
// show only with a photo (without one, the wallpaper shows as it is).
'use strict';
var assert = require('assert');
var fs = require('fs');
var path = require('path');

function read(name) { return fs.readFileSync(path.join(__dirname, '..', 'web', name), 'utf8'); }
var html = read('index.html'), css = read('home.css');

var sky = html.slice(html.indexOf('<div id="sky"'), html.indexOf('<div id="home"'));
var veil = sky.indexOf('class="veil"');
['class="wall day"', 'class="wall night"', 'id="bgA"', 'id="bgB"'].forEach(function (layer) {
  assert.ok(sky.indexOf(layer) >= 0 && sky.indexOf(layer) < veil, layer + ' must lie under the veil');
});
assert.ok(/#sky \.veil \{[^}]*\bopacity: 0;/.test(css), 'no photo, no veil');
assert.ok(/#sky canvas\.on ~ \.veil \{[^}]*\bopacity: 1;/.test(css), 'a photo turns the veil on');
assert.ok(/\.layered #sky canvas, \.layered #sky \.veil \{[^}]*\btransition: opacity 0\.8s !important;/.test(css), 'webOS 3 fades the veil with the photo');
console.log('WebSkyTest: ok');
