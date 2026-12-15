const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const mode=process.argv[2],events={};let dispatched=[],posts=0,gets=0;
class Element {} class HTMLElement extends Element {} class HTMLFormElement extends HTMLElement {}
class Form extends HTMLFormElement {constructor(){super();this.method='post';this.action='http://localhost/sales/41/items';}
 matches(s){return s.includes('.product-card');}querySelector(){return null;}}
const form=new Form();
const current={querySelector(){return null;},replaceChildren(){},querySelectorAll(){return [];},setAttribute(){},removeAttribute(){}};
const next={childNodes:[]};
const root={inert:false,querySelector(s){return s==='.cart'?current:null;},addEventListener(name,fn){events[name]=fn;}};
const document={activeElement:null,querySelector(){return root;},createElement(){return {dataset:{},setAttribute(){}};},
 dispatchEvent(event){assert.equal(root.inert,false,'must release busy state before requesting catalog refresh');dispatched.push(event.type);}};
const context={document,Element,HTMLElement,HTMLFormElement,FormData:class{},Event:class{constructor(type){this.type=type;}},
 URL,location:{origin:'http://localhost',pathname:'/sales/41',href:'http://localhost/sales/41'},window:{},
 DOMParser:class{parseFromString(){return {querySelector(s){return s==='main[data-cart] .cart'?next:null;}};}},
 async fetch(url,options){if(options.method==='POST'){posts++;if(mode==='recover')throw new Error('lost response');}else gets++;
 return {ok:true,url:'http://localhost/sales/41',text:async()=>'<cart>'};}};
vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/cart-update.js','utf8'),context);
(async()=>{
 await events.submit({target:form,preventDefault(){},stopImmediatePropagation(){}});
 assert.equal(posts,1,'must never replay a possibly successful POST');assert.equal(gets,mode==='recover'?1:0);
 assert.deepEqual(dispatched,['pos:catalog-refresh']);assert.equal(root.inert,false);
 console.log('Passed cart hook',mode);
})().catch(e=>{console.error(e);process.exitCode=1;});
