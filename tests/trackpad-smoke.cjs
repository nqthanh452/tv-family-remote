const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const source=fs.readFileSync('docs/index.html','utf8').match(/<script>([\s\S]+)<\/script>/)[1];
const el=new Map();for(const id of ['#status','#text','#hint','#pairPanel','#endpoint','#pairToken','#pair','#form','#mic','#changeTV','#touchpad','#mouseClick','#keyboardForm','#keyboardText','#quickYoutube'])el.set(id,{value:'',hidden:false,events:{},focus(){},setPointerCapture(){},addEventListener(n,f){this.events[n]=f}});
const sent=[],local=new Map();const sandbox={URL,URLSearchParams,location:{hash:'',pathname:'/remote/fake-test-token-not-device-secret/',origin:'https://tv-example.duckdns.org:8443'},history:{replaceState(){}},localStorage:{getItem:k=>local.get(k),setItem:(k,v)=>local.set(k,v)},document:{querySelector:k=>el.get(k),querySelectorAll:()=>[]},window:{isSecureContext:true},fetch:async(url,opt)=>{sent.push(JSON.parse(opt.body));return {ok:true,status:200,json:async()=>({message:'OK'})}},setTimeout,performance,console};
const wait=ms=>new Promise(r=>setTimeout(r,ms));
function event(n,id,x,y){el.get('#touchpad').events[n]({pointerId:id,clientX:x,clientY:y,preventDefault(){}})}
(async()=>{vm.runInNewContext(source,sandbox);await wait(10);
event('pointerdown',1,10,10);event('pointermove',1,30,20);event('pointerup',1,30,20);await wait(100);assert(sent.some(x=>x.type==='pointer'&&x.value==='move:33:16'));
event('pointerdown',2,40,40);event('pointerup',2,40,40);await wait(100);assert(sent.some(x=>x.type==='pointer'&&x.value==='click'));
event('pointerdown',3,10,10);event('pointerdown',4,30,10);event('pointermove',3,10,50);event('pointermove',4,30,50);event('pointerup',3,10,50);event('pointerup',4,30,50);await wait(100);assert(sent.some(x=>x.type==='pointer'&&x.value.startsWith('scroll:')));assert.equal(sent.filter(x=>x.value==='click').length,1);
el.get('#keyboardText').value='khoa học';el.get('#quickYoutube').onclick();await wait(20);assert(sent.some(x=>x.type==='text'&&x.value==='YouTube tìm khoa học'));el.get('#keyboardForm').onsubmit({preventDefault(){}});await wait(20);assert(sent.some(x=>x.type==='keyboard'&&x.value==='khoa học'));
console.log('6 touchpad, gesture and keyboard browser checks passed');})().catch(e=>{console.error(e);process.exit(1)});
