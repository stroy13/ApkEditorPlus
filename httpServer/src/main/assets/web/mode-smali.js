/* Smali highlighting for Ace 1.4.1. Line-oriented rules keep large files editable. */
ace.define('ace/mode/smali_highlight_rules', ['require', 'exports', 'module', 'ace/lib/oop', 'ace/mode/text_highlight_rules'], function(require, exports) {
  'use strict';
  var oop = require('../lib/oop');
  var TextHighlightRules = require('./text_highlight_rules').TextHighlightRules;
  var SmaliHighlightRules = function() {
    this.$rules = { start: [
      { token: 'comment', regex: '#.*$' },
      { token: 'string', regex: '"(?:[^"\\\\]|\\\\.)*(?:"|$)' },
      { token: 'string', regex: "'(?:[^'\\\\]|\\\\.)*(?:'|$)" },
      { token: 'keyword.control', regex: '\\.[A-Za-z][A-Za-z0-9_-]*' },
      { token: ['text', 'keyword'], regex: '^(\\s*)([a-z][a-z0-9_/-]*)(?=\\s|$)' },
      { token: 'support.type', regex: '\\[*L[^;\\s]+;' },
      { token: 'support.type', regex: '\\[+[ZBCSIJFDV]' },
      { token: ['text', 'entity.name.label'], regex: '(^|[\\s,])(:[A-Za-z0-9_.$-]+)' },
      { token: ['keyword.operator', 'entity.name.function'], regex: '(->)([A-Za-z0-9_$<>-]+)' },
      { token: ['text', 'support.type'], regex: '([():])([ZBCSIJFDV]+)(?=[)\\s;\\[]|$)' },
      { token: 'variable.language', regex: '\\b[vp][0-9]+\\b' },
      { token: 'constant.numeric', regex: '-?0x[0-9a-fA-F]+[tTsSlL]?|-?\\b[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?[fFdDtTsSlL]?' },
      { token: 'storage.modifier', regex: '\\b(?:public|private|protected|static|final|abstract|native|interface|synthetic|bridge|constructor|declared-synchronized|synchronized|strictfp|transient|volatile|varargs|enum|annotation|runtime|system|build|method|field|local|param|parameter|prologue|epilogue|restart|packed-switch|sparse-switch|array-data)\\b' },
      { token: 'constant.language', regex: '\\b(?:true|false|null)\\b' }
    ] };
    this.normalizeRules();
  };
  oop.inherits(SmaliHighlightRules, TextHighlightRules);
  exports.SmaliHighlightRules = SmaliHighlightRules;
});
ace.define('ace/mode/smali', ['require', 'exports', 'module', 'ace/lib/oop', 'ace/mode/text', 'ace/mode/smali_highlight_rules'], function(require, exports) {
  'use strict';
  var oop = require('../lib/oop');
  var TextMode = require('./text').Mode;
  var SmaliHighlightRules = require('./smali_highlight_rules').SmaliHighlightRules;
  var Mode = function() { this.HighlightRules = SmaliHighlightRules; this.$behaviour = this.$defaultBehaviour; };
  oop.inherits(Mode, TextMode);
  (function() { this.lineCommentStart = '#'; this.$id = 'ace/mode/smali'; }).call(Mode.prototype);
  exports.Mode = Mode;
});
