const $=id=>document.getElementById(id);
const chat=$('chat'), input=$('message'), status=$('status');
let pending={}, serial=0, history=[];
function addBubble(text, who){const el=document.createElement('div');el.className='bubble '+who;el.textContent=text;chat.appendChild(el);chat.scrollTop=chat.scrollHeight;return el;}
function setStatus(s){status.textContent=s.toUpperCase();}
function openSettings(){$('settings').classList.remove('hidden');$('apiKey').value=window.Android?Android.getApiKey():'';}
function sendMessage(text){text=(text||'').trim();if(!text)return;input.value='';addBubble(text,'user');
 const command=parseAppCommand(text);if(command){const result=Android.openApp(command);addBubble(result,'assistant');Android.speak(result);return;}
 const loading=addBubble('Thinking…','assistant');const id='c'+(++serial);pending[id]=loading;
 history.push({role:'user',text});
 const prompt='You are Yasmin, a helpful, friendly voice assistant. Reply clearly and concisely. User says: '+text;
 Android.askGemini(prompt,id);setStatus('Connecting to Gemini');
}
function parseAppCommand(text){const t=text.toLowerCase().replace(/[!.?]/g,'').trim();const m=t.match(/^(?:please )?(?:open|launch|start)(?: the)? (youtube|chrome|browser|whatsapp|camera|settings|maps|google maps|gmail|play store|calculator)$/);return m?m[1]:null;}
window.nativeCallback=({id,result,error})=>{const el=pending[id];if(!el)return;el.textContent=error?'Error: '+error:result;delete pending[id];setStatus('Your AI companion');if(result){history.push({role:'assistant',text:result});Android.speak(result);}};
window.nativeEvent=(name,value)=>{if(name==='voiceStatus')setStatus(value);if(name==='voiceResult'&&value){input.value=value;sendMessage(value);}if(name==='appResult')addBubble(value,'assistant');};
$('send').onclick=()=>sendMessage(input.value);
input.addEventListener('keydown',e=>{if(e.key==='Enter')sendMessage(input.value);});
$('mic').onclick=()=>{if(window.Android)Android.listen();else setStatus('Voice is available in the Android app');};
$('settingsBtn').onclick=openSettings;
$('closeSettings').onclick=()=>$('settings').classList.add('hidden');
$('saveKey').onclick=()=>{Android.saveApiKey($('apiKey').value);$('settings').classList.add('hidden');addBubble('Gemini API key saved on this device.','assistant');};
document.querySelectorAll('[data-prompt]').forEach(b=>b.onclick=()=>sendMessage(b.dataset.prompt));
