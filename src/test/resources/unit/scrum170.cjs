const assert = require('node:assert/strict'), vm = require('node:vm'), fs = require('node:fs');
const [scenario, ...args] = process.argv.slice(2);
const listeners={}, windowListeners={}, formEvents={};
let query = scenario==='filters'?args[0]:'sandwich', category=scenario==='filters'?args[1]:'', page=scenario==='filters'?args[2]:'2';
const input={value:query,addEventListener(){}};
const form={action:'http://localhost/sales/41',querySelector(s){return s.includes('input')?input:s==='.chip.active'?{value:category}:null;},querySelectorAll(){return [];},addEventListener(n,f){formEvents[n]=f;}};
let price='280000',serverPrice=scenario==='refresh'?args[1]:'200000',busy=false,intervals=[],calls=[],queue=[],redirect,focusRestored=false;
const focused={closest(){return {querySelector(){return {value:'SP016'};}};}};
const card={querySelector(s){return s==='button'?{focus(){focusRestored=true;}}:{value:'SP016'};}};
const results={setAttribute(){},removeAttribute(){},contains(value){return scenario==='restore-focus' && value===focused;},
 replaceChildren(value){price=value;},querySelectorAll(s){return s==='form.product-card'?[card]:[{}];},querySelector(){return null;},addEventListener(){}};
const status={};
const document={hidden:false,activeElement:scenario==='restore-focus'?focused:null,
 querySelector(s){return {'[data-product-search]':form,'#product-results':results,'#product-search-status':status}[s] ?? (s.includes('[inert]')&&busy?{}:null);},addEventListener(n,f){listeners[n]=f;}};
const url=new URL('http://localhost/sales/41');if(query)url.searchParams.set('q',query);if(category)url.searchParams.set('category',category);url.searchParams.set('page',page);
const context={document,window:{addEventListener(n,f){windowListeners[n]=f;},setInterval(f,ms){intervals.push({f,ms});},location:{assign(value){redirect=value;}}},
 URL,location:{href:url.href},history:{replaceState(){}},AbortController,DOMException,clearTimeout,setTimeout,
 decorateProductImages(){},HTMLButtonElement:class{},
 DOMParser:class{parseFromString(text){return {querySelector(){return text==='MISSING'?null:{childNodes:[text]};}};}},
 fetch(url,options){calls.push({url:new URL(url),options});return new Promise((resolve,reject)=>queue.push({resolve,reject}));}};
vm.runInNewContext(fs.readFileSync('src/main/resources/static/js/product-search.js','utf8'),context);
const tick=()=>new Promise(resolve=>setImmediate(resolve));
const refresh=()=>windowListeners.focus();
async function respond(options={}){queue.shift().resolve({ok:true,redirected:false,text:async()=>serverPrice,...options});await tick();}
(async()=>{
 assert.equal(intervals.length,1);assert.equal(intervals[0].ms,10000);
 switch(scenario){
 case 'refresh':
  ({focus:refresh,visibility:listeners.visibilitychange,cart:listeners['pos:catalog-refresh'],timer:intervals[0].f})[args[0]]();
  await respond();assert.equal(price,serverPrice);assert.equal(calls[0].options.cache,'no-store');break;
 case 'filters':
  refresh();await respond();assert.equal(calls[0].url.searchParams.get('q')??'',query);
  assert.equal(calls[0].url.searchParams.get('category')??'',category);assert.equal(calls[0].url.searchParams.get('page'),page);break;
 case 'hidden': document.hidden=true;refresh();assert.equal(calls.length,0);document.hidden=false;listeners.visibilitychange();await respond();assert.equal(price,serverPrice);break;
 case 'cart-busy': busy=true;refresh();assert.equal(calls.length,0);busy=false;listeners['pos:catalog-refresh']();await respond();assert.equal(price,serverPrice);break;
 case 'query-edit':input.value='new query';refresh();assert.equal(calls.length,0);break;
 case 'category-edit':context.location.href+='&category=other';refresh();assert.equal(calls.length,0);break;
 case 'overlap':refresh();refresh();intervals[0].f();assert.equal(calls.length,1);await respond();refresh();await respond();assert.equal(calls.length,2);break;
 case 'http-error':case 'network-error':case 'missing-results':
  refresh();if(scenario==='network-error'){queue.shift().reject(new Error('offline'));await tick();}
  else await respond(scenario==='http-error'?{ok:false}:{text:async()=>'MISSING'});
  assert.equal(price,'280000');assert.match(status.textContent,/Chưa tải/);
  refresh();await respond();assert.equal(price,serverPrice);break;
 case 'login-redirect':refresh();await respond({redirected:true,url:'http://localhost/login'});assert.equal(redirect,'http://localhost/login');assert.equal(price,'280000');break;
 case 'stale-response':
  refresh();const old=calls[0];input.value='new query';formEvents.submit({preventDefault(){},submitter:null});
  assert.equal(old.options.signal.aborted,true);await respond({text:async()=>'OLD'});assert.equal(price,'280000');
  await respond({text:async()=>'NEW'});assert.equal(price,'NEW');assert.equal(calls[1].url.searchParams.get('q'),'new query');break;
 case 'restore-focus':refresh();await respond();assert.equal(focusRestored,true);break;
 default:throw new Error('Unknown scenario '+scenario);
 }
 console.log('Passed',scenario,...args);
})().catch(e=>{console.error(e);process.exitCode=1;});
