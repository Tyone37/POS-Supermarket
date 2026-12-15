const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const listeners = {}, windowListeners = {};
const input = {value: 'sandwich', addEventListener() {}};
const form = {action:'http://localhost/sales/41', querySelector(s) {return s.includes('input') ? input : null;}, querySelectorAll() {return [];}, addEventListener() {}};
let renderedPrice = 280000, serverPrice = 200000, busy = false, intervals = [];
const results = {setAttribute(){},removeAttribute(){},contains(){return false;},replaceChildren(price){renderedPrice = price;}, querySelectorAll(){return [{}];},querySelector(){return null;},addEventListener(){}};
const status = {};
const document = {hidden:false, activeElement:null,
 querySelector(s){return {'[data-product-search]':form,'#product-results':results,'#product-search-status':status}[s] ?? (s.includes('[inert]') && busy ? {} : null);},
 addEventListener(name,fn){listeners[name]=fn;}};
let requests = [], queued = [];
const context = {document,window:{addEventListener(name,fn){windowListeners[name]=fn;},setInterval(fn,ms){intervals.push({fn,ms});}},
 URL, location:{href:'http://localhost/sales/41?q=sandwich&page=2'}, history:{replaceState(){}},
 AbortController, DOMException, clearTimeout, setTimeout,
 decorateProductImages(){},
 DOMParser:class {parseFromString(text){return {querySelector(){return {childNodes:[Number(text)]};}};}},
 fetch(url,options){requests.push({url:String(url),options}); return new Promise(resolve=>queued.push(()=>resolve({ok:true,redirected:false,text:async()=>String(serverPrice)})));}
};
vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/product-search.js','utf8'),context);
const tick = () => new Promise(resolve => setImmediate(resolve));
(async()=>{
 assert.equal(intervals.length,1); assert.equal(intervals[0].ms,10000);
 windowListeners.focus(); assert.equal(requests.length,1);
 assert.match(requests[0].url,/q=sandwich&page=2/); assert.equal(requests[0].options.cache,'no-store');
 intervals[0].fn(); assert.equal(requests.length,1,'must not overlap requests');
 queued.shift()(); await tick(); assert.equal(renderedPrice,200000,'manager price reaches visible catalog without reload');
 serverPrice=190000; listeners['pos:catalog-refresh'](); queued.shift()(); await tick(); assert.equal(renderedPrice,190000);
 document.hidden=true; intervals[0].fn(); assert.equal(requests.length,2);
 document.hidden=false; busy=true; windowListeners.focus(); assert.equal(requests.length,2);
 busy=false; input.value='unfinished query'; listeners.visibilitychange(); assert.equal(requests.length,2,'do not overwrite a new search');
 input.value='sandwich'; listeners.visibilitychange(); queued.shift()(); await tick(); assert.equal(requests.length,3);
 console.log('SCRUM-170 isolated catalog refresh checks passed');
})().catch(e=>{console.error(e);process.exitCode=1;});
