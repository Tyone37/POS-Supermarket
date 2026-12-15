const assert = require('node:assert/strict');
const fs = require('node:fs'), vm = require('node:vm');
const [scenario, raw, ...args] = process.argv.slice(2);
const events = {}, forms = {};
let error = '', caret;
const input = {name:'cashReceived', value:'', selectionStart:0,
 setCustomValidity(value){error=value;},setSelectionRange(start,end){caret=[start,end];},
 addEventListener(name,fn){events[name]=fn;},form:{addEventListener(name,fn){forms[name]=fn;}}};
class InputEvent {constructor(data,inputType){this.data=data;this.inputType=inputType;}}
const document = {activeElement:input,querySelectorAll(selector){assert.equal(selector,'[data-exchange-money]');return [input];}};
const context = vm.createContext({document,InputEvent});
vm.runInContext(fs.readFileSync('src/main/resources/static/js/exchange-money-input.js','utf8'),context);
function enter(value,event){input.value=value;input.selectionStart=value.length;events.input(event);}
function submitted(){let value;forms.formdata({formData:{set(name,raw){assert.equal(name,'cashReceived');value=raw;}}});return value;}
assert.equal(input.type,'text'); assert.equal(input.inputMode,'decimal');
switch(scenario){
 case 'typing-whole':
 case 'typing-fraction': {
  for (const ch of (scenario==='typing-whole'?'2000000':'20000,50')) {
   enter(input.value+ch,new InputEvent(ch,'insertText'));
  }
  assert.equal(input.value,scenario==='typing-whole'?'2.000.000':'20.000,50');
  assert.equal(submitted(),scenario==='typing-whole'?'2000000':'20000.50');assert.equal(error,'');break;
 }
 case 'error-recovery':
  enter('20abc');assert.notEqual(error,'');enter('20000');assert.equal(error,'');assert.equal(submitted(),'20000');
  enter('',new InputEvent(null,'deleteContentBackward'));assert.notEqual(error,'');assert.equal(submitted(),'');break;
 case 'valid':
 case 'blur':
  enter(raw);if(scenario==='blur')events.blur();
  assert.equal(input.value,args[0]);assert.equal(submitted(),args[1]);assert.equal(error,'');break;
 case 'invalid':
  enter(raw);assert.notEqual(error,'');assert.equal(submitted(),'');break;
 case 'zero':
  enter(raw);assert.notEqual(error,'');assert.match(submitted(),/^0(?:\.00)?$/);break;
 case 'edit':
  enter(raw,new InputEvent(args[0],args[1]));assert.equal(input.value,args[2]);assert.equal(submitted(),args[3]);assert.equal(error,'');
  assert.ok(caret[0]>=0 && caret[1]<=input.value.length);break;
 default:throw new Error('Unknown scenario '+scenario);
}
console.log('Passed',scenario,raw);
