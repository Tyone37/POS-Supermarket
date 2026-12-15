const assert = require('node:assert/strict');
const fs = require('node:fs'), vm = require('node:vm');
const events = {}, forms = {};
let error = '';
const input = {name:'cashReceived', value:'', selectionStart:0, classList:{add(){}},
 setCustomValidity(value){error=value;},setSelectionRange(){},
 addEventListener(name,fn){events[name]=fn;},form:{addEventListener(name,fn){forms[name]=fn;}}};
class InputEvent {constructor(data,inputType='insertText'){this.data=data;this.inputType=inputType;}}
const document = {activeElement:input,querySelectorAll(){return [input];}};
const context = vm.createContext({document,InputEvent});
vm.runInContext(fs.readFileSync('src/main/resources/static/js/exchange-money-input.js','utf8'),context);
function enter(value, event){input.value=value;input.selectionStart=value.length;events.input(event);}
function submitted(){let value;forms.formdata({formData:{set(name,raw){assert.equal(name,'cashReceived');value=raw;}}});return value;}
for(const [raw,display] of [['20000','20.000'],['200000','200.000'],['2000000','2.000.000']]){
 enter(raw); assert.equal(input.value,display); assert.equal(submitted(),raw);assert.equal(error,'');
}
enter('20.0000',new InputEvent('0')); assert.equal(input.value,'200.000');assert.equal(submitted(),'200000');
enter('200.00',new InputEvent(null,'deleteContentBackward'));assert.equal(input.value,'20.000');
enter('20.000,50');assert.equal(input.value,'20.000,50');assert.equal(submitted(),'20000.50');
enter('20.000,00');events.blur();assert.equal(input.value,'20.000');assert.equal(submitted(),'20000');
enter('0,01');assert.equal(submitted(),'0.01');assert.equal(error,'');
enter('9.999.999.999.999.999,99');assert.equal(submitted(),'9999999999999999.99');
for(const invalid of ['-20','20abc','20.00','20,001','10.000.000.000.000.000']){enter(invalid);assert.notEqual(error,'');assert.equal(submitted(),'');}
enter('0');assert.notEqual(error,'');
console.log('SCRUM-171 exact money formatting and submission checks passed');
