(function(){
if(window.__veilCallInstalled||typeof api!=='function'||typeof encrypt!=='function'||typeof RTCPeerConnection==='undefined'||!navigator.mediaDevices?.getUserMedia)return;
const chat=document.getElementById('chat');if(!chat)return;window.__veilCallInstalled=true;
const panel=document.createElement('details'),summary=document.createElement('summary');summary.textContent='Audio calling · experimental';panel.append(summary);
const note=document.createElement('p');note.className='muted';note.textContent='Direct calls can reveal your IP address to the other participant and STUN provider. No relay; some networks will not connect. Microphone requires consent. Use only with someone you trust.';panel.append(note);
function btn(t){const b=document.createElement('button');b.type='button';b.className='secondary';b.textContent=t;return b;}
const enable=btn('Enable audio calls'),dial=btn('Start audio call'),accept=btn('Accept'),decline=btn('Decline'),mute=btn('Mute'),end=btn('End call');
const info=document.createElement('p');info.className='status';info.textContent='Calls disabled';const audio=document.createElement('audio');audio.autoplay=true;audio.hidden=true;panel.append(enable,info,dial,accept,decline,mute,end,audio);chat.append(panel);
let enabled=false,c=null,seen=new Set(),match=null,polling=false,pollFailures=0;
function valid(x){return x&&current===x.session&&current.match===x.match&&current.key===x.key&&!chat.hidden;}
function view(t){info.textContent=t;dial.hidden=!enabled||!!c;accept.hidden=c?.state!=='ring';decline.hidden=c?.state!=='ring';mute.hidden=!c?.stream;end.hidden=!c;enable.textContent=enabled?'Disable audio calls':'Enable audio calls';}
function make(id,state){return{id,session:current,match:current.match,key:current.key,token:current.token,state,created:Date.now(),pc:null,stream:null,timer:null};}
async function signal(x,type,sdp){if(!valid(x))throw Error('Session changed');const msg={id:x.id,type};if(sdp)msg.sdp=sdp;const ct=await encrypt(x,enc.encode(JSON.stringify(msg)));if(!valid(x))throw Error('Session changed');await api(x,'call','send',{match:x.match,...ct});}
function close(text,notify=false){const x=c;c=null;if(x){clearTimeout(x.timer);if(x.pc){x.pc.onconnectionstatechange=null;x.pc.ontrack=null;try{x.pc.close()}catch{}}x.stream?.getTracks().forEach(t=>t.stop());if(notify&&valid(x))signal(x,'end').catch(()=>{});}audio.pause();audio.srcObject=null;mute.textContent='Mute';view(text);}
window.__veilEndCall=()=>{close('Call ended',true);enabled=false;view('Calls disabled');};
function timeout(x,ms=45000){clearTimeout(x.timer);x.timer=setTimeout(()=>{if(c===x)close('Call timed out',true)},ms);}
function consent(){return confirm('Direct audio calling may reveal your IP address to the other participant. Do you agree?');}
enable.onclick=()=>{if(enabled){close('Calls disabled',true);enabled=false;view('Calls disabled');return;}if(!consent())return;enabled=true;view('Ready for audio calls');};
dial.onclick=async()=>{if(!enabled||c||!current?.key||!consent())return;const x=make(hex(crypto.getRandomValues(new Uint8Array(16))),'invite');c=x;view('Calling… waiting for acceptance');timeout(x);try{await signal(x,'invite')}catch{if(c===x)close('Call invitation failed')}};
decline.onclick=()=>close('Call declined',true);end.onclick=()=>close('Call ended',true);
mute.onclick=()=>{if(!c?.stream)return;const tracks=c.stream.getAudioTracks(),next=!tracks[0]?.enabled;tracks.forEach(t=>t.enabled=next);mute.textContent=next?'Mute':'Unmute';};
async function prepare(x){
 const stream=await navigator.mediaDevices.getUserMedia({audio:true,video:false});
 if(c!==x||!valid(x)){stream.getTracks().forEach(t=>t.stop());throw Error('Cancelled');}
 x.stream=stream;
 const pc=new RTCPeerConnection({iceServers:[{urls:'stun:stun.l.google.com:19302'}]});x.pc=pc;
 stream.getAudioTracks().forEach(t=>pc.addTrack(t,stream));
 pc.ontrack=e=>{if(c!==x||!valid(x))return;audio.srcObject=e.streams[0]||new MediaStream([e.track]);audio.play().catch(()=>{if(c===x)view('Tap speaker playback');});};
 pc.onconnectionstatechange=()=>{if(c!==x)return;const s=pc.connectionState;if(s==='connected'){clearTimeout(x.timer);x.state='connected';view('Audio call connected');}else if(s==='failed'||s==='closed'){close('Direct connection unavailable',true);}else if(s==='disconnected'){view('Connection interrupted');timeout(x,12000);}};
 view('Connecting microphone…');return pc;
}
async function gather(pc){if(pc.iceGatheringState==='complete')return;await new Promise(resolve=>{let timer;const done=()=>{clearTimeout(timer);pc.removeEventListener('icegatheringstatechange',check);resolve();};const check=()=>{if(pc.iceGatheringState==='complete')done();};timer=setTimeout(done,8000);pc.addEventListener('icegatheringstatechange',check);check();});}
async function offer(x){const pc=await prepare(x);await pc.setLocalDescription(await pc.createOffer());await gather(pc);if(c!==x||!valid(x))return;x.state='answer';await signal(x,'offer',pc.localDescription.sdp);if(c===x)view('Connecting audio…');}
accept.onclick=async()=>{const x=c;if(!x||x.state!=='ring'||!consent())return;x.state='offer';view('Accepted · waiting for offer');timeout(x);try{await signal(x,'accept')}catch{if(c===x)close('Acceptance failed')}};
async function receive(m,s){
 if(!/^[a-f0-9]{32}$/.test(m?.id||'')||!['invite','accept','offer','answer','end'].includes(m.type))return;
 if(m.type==='invite'){if(!enabled||c||Date.now()-s.timestamp>30000)return;c=make(m.id,'ring');panel.open=true;view('Incoming audio call');timeout(c,30000);return;}
 const x=c;if(!x||x.id!==m.id||!valid(x))return;
 if(m.type==='end'){close('Other participant ended the call');return;}
 try{
 if(m.type==='accept'&&x.state==='invite'){x.state='negotiating';timeout(x);await offer(x);}
 if(m.type==='offer'&&x.state==='offer'&&typeof m.sdp==='string'&&m.sdp.length<20000){x.state='negotiating';timeout(x);const pc=await prepare(x);await pc.setRemoteDescription({type:'offer',sdp:m.sdp});await pc.setLocalDescription(await pc.createAnswer());await gather(pc);if(c!==x||!valid(x))return;await signal(x,'answer',pc.localDescription.sdp);if(c===x&&x.state!=='connected')view('Connecting audio…');}
 if(m.type==='answer'&&x.state==='answer'&&typeof m.sdp==='string'&&m.sdp.length<20000){x.state='negotiating';await x.pc.setRemoteDescription({type:'answer',sdp:m.sdp});}
 }catch{if(c===x)close('Call unavailable or microphone denied',true);}
}
async function poll(){
 const s=current;
 if(!s?.key||chat.hidden||match!==s.match){if(c)close('Conversation changed');if(match!==s?.match){enabled=false;seen.clear();}match=s?.match||null;view(enabled?'Ready for audio calls':'Calls disabled');}
 if(!enabled||!s?.key||chat.hidden||polling)return;polling=true;
 try{const snapshot={token:s.token,match:s.match,key:s.key};const {data}=await api(snapshot,'call','read',{match:snapshot.match});if(current!==s||s.match!==snapshot.match||!enabled)return;pollFailures=0;for(const row of data){if(seen.has(row.id))continue;seen.add(row.id);if(seen.size>200)seen.delete(seen.values().next().value);try{const m=JSON.parse(dec.decode(await decrypt(snapshot,row.nonce,row.ciphertext)));if(current!==s||s.match!==snapshot.match||!enabled)break;await receive(m,{timestamp:Date.parse(row.created_at)});}catch{}}}
 catch{if(c&&++pollFailures>=3)close('Signaling unavailable');}finally{polling=false;}
}
const speaker=btn('Play call audio');speaker.onclick=()=>audio.play().catch(()=>{});panel.append(speaker);
setInterval(poll,4000);new MutationObserver(()=>{if(chat.hidden){close('Conversation ended');enabled=false;view('Calls disabled');}}).observe(chat,{attributes:true,attributeFilter:['hidden']});
document.addEventListener('visibilitychange',()=>{if(document.hidden)window.__veilEndCall();});window.addEventListener('pagehide',()=>window.__veilEndCall());view('Calls disabled');
})();