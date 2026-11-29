(function(){
if(window.__veilFriendsInstalled||typeof api!=='function'||typeof hex!=='function')return;
const home=document.getElementById('home');if(!home)return;window.__veilFriendsInstalled=true;
const panel=document.createElement('details');panel.id='veil-friends-messenger';const heading=document.createElement('summary');heading.textContent='Friends · Messenger';panel.append(heading);
const note=document.createElement('p');note.textContent='Persistent encrypted chats with invited friends. No automatic expiry. Keep your app data: deleting it or changing devices can lose your chat keys. Invite codes are secret; only share them with your intended friend. No automatic phonebook upload.';panel.append(note);
function el(tag,t){const e=document.createElement(tag);if(t)e.textContent=t;return e;}
function btn(t,fn){const b=el('button',t);b.type='button';b.className='secondary';if(fn)b.onclick=fn;return b;}
const info=el('p','Open Friends to start'),inbox=el('div'),threadView=el('div'),history=el('div');history.style.cssText='max-height:55vh;overflow:auto;display:flex;flex-direction:column;gap:8px;padding:10px 0';history.setAttribute('role','log');
const input=el('textarea');input.placeholder='Message';input.maxLength=2000;input.rows=2;
const attachment=el('input');attachment.type='file';attachment.accept='image/jpeg,image/png,image/webp,application/pdf,text/plain,video/mp4';attachment.setAttribute('aria-label','Select attachment');
const types={'image/jpeg':'jpg','image/png':'png','image/webp':'webp','application/pdf':'pdf','text/plain':'txt','video/mp4':'mp4','audio/mp4':'m4a'};
const caption=el('h3'),inviteBox=el('div'),search=el('input');search.placeholder='Search friends';search.setAttribute('aria-label','Search friends');let session=null,active=null,busy=false,threads=[],saved={},older=[],lastRows=[],fingerprint='',timer=null,pageBefore=null,previousPages=[],voiceDraft=null;
const lastPreview=new Map();const keyName='veil-friends-v1';function persist(){localStorage.setItem(keyName,JSON.stringify({token:session.token,keys:saved}));}
function random(){return hex(crypto.getRandomValues(new Uint8Array(32)));}
async function hash(t){return hex(new Uint8Array(await crypto.subtle.digest('SHA-256',enc.encode(t))));}
async function key(t){const raw=await crypto.subtle.digest('SHA-256',enc.encode('VEIL friends encryption v1:'+saved[t].code+':'+t));return crypto.subtle.importKey('raw',raw,{name:'AES-GCM'},false,['encrypt','decrypt']);}
async function req(action,extra={}){return (await api(session,'friends',action,extra)).data;}
function notify(action,extra={}){try{if(typeof VeilFriends!=='undefined')VeilFriends.postMessage(JSON.stringify({action,...extra}));}catch{}}
async function init(){if(session)return;const raw=localStorage.getItem(keyName);if(raw){const v=JSON.parse(raw);if(!/^[a-f0-9]{64}$/.test(v.token))throw Error('Invalid device');session={token:v.token};saved=v.keys||{};}else{session={token:random()};persist();}try{await req('register');}catch(e){session=null;throw e;}}
async function run(fn){if(busy)return;busy=true;try{await init();await fn();}catch(e){info.textContent='Request failed. Check connection or storage limit.';}finally{busy=false;}}
function invite(t){const code=saved[t]?.code;if(!code)return;inviteBox.replaceChildren(el('p','Invitation code · valid for 7 days, single use'));const field=el('input');field.readOnly=true;field.value=code;field.onclick=()=>field.select();inviteBox.append(field,btn('Choose contact & invite',()=>notify('invite',{code})),btn('Copy invite code',()=>navigator.clipboard?.writeText(code).catch(()=>{field.select();}))); }
function renderInbox(){inbox.replaceChildren();for(const t of threads){const name=saved[t.id]?.name||'Friend';if(!name.toLowerCase().includes(search.value.trim().toLowerCase()))continue;const row=btn(name+' · '+(t.blocked?'Blocked':t.connected?'Chat':'Invitation pending')+(t.unread_count?' · '+t.unread_count+' unread':''),()=>run(async()=>{cancelVoice();window.__veilEndFriendCall?.();active=t;older=[];lastRows=[];pageBefore=null;previousPages=[];fingerprint='';caption.textContent=name;showMessengerView('chat');clearPeer();inviteBox.replaceChildren();if(!t.connected&&!t.blocked)invite(t.id);await refreshChat();await refreshPeer();}));row.style.cssText='display:flex;align-items:center;gap:12px;width:100%;text-align:left;margin:0;padding:14px 8px;border-radius:0;border:0;border-bottom:1px solid #332e43;background:transparent;color:#f4f1ff';row.replaceChildren();const avatar=el('span',name.slice(0,1).toUpperCase());avatar.style.cssText='display:grid;place-items:center;flex:none;width:44px;height:44px;border-radius:50%;background:#342b4d;color:#c8b6ff;font-weight:bold';const detail=el('span');detail.style.cssText='flex:1;min-width:0';const nm=el('strong',name);const sub=el('small',t.blocked?'Blocked':t.connected?(lastPreview.get(t.id)||'Private conversation'):'Invitation pending');sub.style.cssText='display:block;color:#b8b0c7;margin-top:4px';detail.append(nm,sub);const meta=el('span');meta.className='vf-row-meta';const stamp=new Date(t.last_activity||t.created_at);if(!Number.isNaN(stamp.getTime()))meta.append(el('small',stamp.toDateString()===new Date().toDateString()?stamp.toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'}):stamp.toLocaleDateString([],{day:'numeric',month:'short'})));if(t.unread_count){const count=el('span',String(t.unread_count));count.className='vf-count';meta.append(count);}row.classList.add('vf-chat-row');avatar.className='vf-avatar';detail.className='vf-row-detail';row.append(avatar,detail,meta);inbox.append(row);}if(!threads.length)inbox.append(el('p','No friends yet. Create an invitation or enter a code.'));if(threads.length&&!inbox.children.length)inbox.append(el('p','No matching friends.'));const total=threads.reduce((n,t)=>n+Number(t.unread_count||0),0);heading.textContent='Friends · Messenger'+(total?' · '+total+' unread':'');}
search.oninput=renderInbox;
async function refreshInbox(){threads=await req('inbox');renderInbox();const unread=await req('unread');notify('unread',{latest:unread.latest});}
const create=btn('New friend / invite',()=>run(async()=>{cancelVoice();window.__veilEndFriendCall?.();const name=prompt('Name for this friend (only saved on this device)');if(!name?.trim())return;const code=random();const {thread}=await req('create',{invite:await hash('VEIL friend invite v1:'+code)});saved[thread]={name:name.trim().slice(0,60),code};persist();await refreshInbox();active=threads.find(t=>t.id===thread);if(!active)throw Error('Invitation unavailable');caption.textContent=saved[thread].name;showMessengerView('chat');clearPeer();older=[];lastRows=[];history.replaceChildren();invite(thread);await refreshChat();}));
const join=btn('Enter friend invitation',()=>run(async()=>{const code=(prompt('Paste the 64-character invitation code')||'').trim().toLowerCase();if(!/^[a-f0-9]{64}$/.test(code)){info.textContent='Invalid invitation code';return;}const name=prompt('Name for this friend')?.trim();if(!name)return;const {thread}=await req('join',{invite:await hash('VEIL friend invite v1:'+code)});saved[thread]={name:name.slice(0,60),code};persist();await refreshInbox();info.textContent='Friend connected. Open your conversation.';}));
function voiceReady(){return typeof VeilFriendVoice!=='undefined'&&!window.__veilCallActive&&!window.__veilFriendCallActive&&!window.__veilVoiceActive&&!voiceDraft;}
function cancelVoice(){if(!voiceDraft)return;voiceDraft.cancelled=true;try{VeilFriendVoice.postMessage(JSON.stringify({action:'cancel'}));}catch{}}
function validVoice(raw){const a=new Uint8Array(raw);return a.length>=12&&a.length<=512000&&a[4]===102&&a[5]===116&&a[6]===121&&a[7]===112;}
async function uploadVoice(d,raw){
 if(!validVoice(raw)||active?.id!==d.thread||saved[d.thread]?.code!==d.code||home.hidden||!panel.open||document.hidden||d.cancelled)throw Error('Voice unavailable');
 const k=await key(d.thread),iv=crypto.getRandomValues(new Uint8Array(12)),hi=crypto.getRandomValues(new Uint8Array(12)),meta={veilFile:1,name:'Voice message',type:'audio/mp4',size:raw.byteLength,voice:true};
 const payload=await crypto.subtle.encrypt({name:'AES-GCM',iv,additionalData:enc.encode(d.thread+':file')},k,raw);
 const header=await crypto.subtle.encrypt({name:'AES-GCM',iv:hi,additionalData:enc.encode(d.thread)},k,enc.encode(JSON.stringify(meta)));
 if(active?.id!==d.thread||saved[d.thread]?.code!==d.code||home.hidden||!panel.open||document.hidden||d.cancelled)throw Error('Conversation changed');
 await api(session,'friend-file','send',{thread:d.thread,nonce:hex(iv),payload:b64(payload),header:b64(header),headerNonce:hex(hi)});
 pageBefore=null;previousPages=[];await refreshChat();history.scrollTop=history.scrollHeight;info.textContent='Voice message sent';
}
const recordVoice=btn('Record voice message',()=>{
 if(busy||!active?.connected||active.blocked||!saved[active.id]||!voiceReady())return;
 voiceDraft={thread:active.id,code:saved[active.id].code,cancelled:false};
 window.__veilVoiceActive=true;recordVoice.disabled=true;
 try{VeilFriendVoice.postMessage(JSON.stringify({action:'record'}));}catch{voiceDraft=null;window.__veilVoiceActive=false;recordVoice.disabled=false;info.textContent='Recording unavailable';}
});
if(typeof VeilFriendVoice!=='undefined')VeilFriendVoice.onmessage=async e=>{
 const d=voiceDraft;if(!d)return;voiceDraft=null;window.__veilVoiceActive=false;recordVoice.disabled=false;
 try{const m=JSON.parse(e.data);if(m.action!=='recorded'||d.cancelled)return;if(busy){info.textContent='Connection busy. Please record again.';return;}busy=true;try{await uploadVoice(d,bytes(m.data));}finally{busy=false;}}
 catch{info.textContent='Voice message not sent. Check connection or storage limit.';}
};
async function render(rows){const t=active?.id;if(!t)return;const k=saved[t]?await key(t):null;const nodes=[];let day='';for(const m of rows){const date=new Date(m.created_at).toLocaleDateString([],{weekday:'short',day:'numeric',month:'short'});if(date!==day){day=date;const divider=el('span',date);divider.className='vf-day';nodes.push(divider);}const bubble=el('div');bubble.className='vf-bubble '+(m.own?'vf-own':'vf-peer');bubble.style.cssText='max-width:82%;align-self:'+(m.own?'flex-end':'flex-start')+';background:'+(m.own?'#514276':'#292438')+';color:#fff;padding:10px;border-radius:14px;overflow-wrap:anywhere';let text='Encrypted message (key unavailable)';try{if(k)text=dec.decode(await crypto.subtle.decrypt({name:'AES-GCM',iv:unhex(m.nonce),additionalData:enc.encode(t)},k,bytes(m.ciphertext)));}catch{}let meta=null;try{const candidate=JSON.parse(text);if(candidate?.veilFile===1&&Object.hasOwn(types,candidate.type)&&typeof candidate.name==='string'&&Number.isInteger(candidate.size)&&candidate.size>0&&candidate.size<=950000)meta=candidate;}catch{}
const p=el('div',meta?(meta.voice===true&&meta.type==='audio/mp4'?'Voice message':'Attachment: '+meta.name)+' · '+Math.ceil(meta.size/1024)+' KB':text);if(!pageBefore&&m===rows[rows.length-1])lastPreview.set(t,(m.own?'You: ':'')+p.textContent.slice(0,100));p.style.whiteSpace='pre-wrap';bubble.append(p,el('small',new Date(m.created_at).toLocaleString()+(m.own?(Number(active?.peer_read||0)>=m.id?' · Read ✓✓':' · Sent ✓'):'')));if(meta&&meta.voice===true&&meta.type==='audio/mp4'){const play=btn('▶ Play voice message',()=>run(async()=>{if(active?.id!==t||!voiceReady())return;const {data}=await api(session,'friend-file','get',{thread:t,message:m.id});const raw=await crypto.subtle.decrypt({name:'AES-GCM',iv:unhex(data.nonce),additionalData:enc.encode(t+':file')},k,bytes(data.payload));if(raw.byteLength!==meta.size||!validVoice(raw)||active?.id!==t||!voiceReady()||home.hidden||!panel.open||document.hidden)throw Error('Voice unavailable');VeilFriendVoice.postMessage(JSON.stringify({action:'play',data:b64(raw)}));}));bubble.append(play);}else if(meta&&meta.type!=='audio/mp4'){const download=btn('Save attachment',()=>run(async()=>{if(active?.id!==t||!confirm('Save this file to your device? Only open files you trust.'))return;const {data}=await api(session,'friend-file','get',{thread:t,message:m.id});const raw=await crypto.subtle.decrypt({name:'AES-GCM',iv:unhex(data.nonce),additionalData:enc.encode(t+':file')},k,bytes(data.payload));if(raw.byteLength!==meta.size||active?.id!==t)throw Error('Attachment mismatch');const url=URL.createObjectURL(new Blob([raw],{type:'application/octet-stream'}));const a=el('a');a.href=url;a.download='VEIL-attachment.'+types[meta.type];a.click();setTimeout(()=>URL.revokeObjectURL(url),15000);}));bubble.append(download);}
const del=btn('⋮',()=>run(async()=>{const all=m.own&&confirm('Delete for everyone? Choose Cancel to select delete for me.');if(!all&&!confirm('Delete only for me?'))return;await req(all?'delete_everyone':'delete_me',{thread:t,message:m.id});older=older.filter(x=>x.id!==m.id);fingerprint='';await refreshChat();}));del.setAttribute('aria-label','Message deletion options');del.className='vf-message-menu';bubble.append(del);nodes.push(bubble);}if(active?.id!==t)return;const atBottom=history.scrollHeight-history.scrollTop-history.clientHeight<100;history.replaceChildren(...nodes);if(atBottom)history.scrollTop=history.scrollHeight;}
async function refreshChat(){if(!active)return;const t=active.id;const fresh=threads.find(x=>x.id===t);if(fresh)active=fresh;const rows=await req('read',{thread:t,...(pageBefore?{before:pageBefore}:{})});if(active?.id!==t)return;lastRows=rows;if(!pageBefore&&!rows.length)lastPreview.delete(t);const all=rows;const sig=all.map(m=>m.id).join(',')+':'+(active.peer_read||0);if(sig!==fingerprint){await render(all);fingerprint=sig;}if(!pageBefore&&!document.hidden&&panel.open&&!home.hidden&&active?.id===t&&rows.length)await req('seen',{thread:t,message:rows[rows.length-1].id});send.disabled=sendFile.disabled=!active.connected||active.blocked||!saved[t];recordVoice.disabled=send.disabled||!voiceReady();if(active.connected)inviteBox.replaceChildren();}
const send=btn('Send',()=>run(async()=>{const t=active?.id,value=input.value.trim();if(!t||!value||!saved[t]||!active.connected||active.blocked)return;const iv=crypto.getRandomValues(new Uint8Array(12)),ct=await crypto.subtle.encrypt({name:'AES-GCM',iv,additionalData:enc.encode(t)},await key(t),enc.encode(value));await req('send',{thread:t,nonce:hex(iv),ciphertext:b64(ct)});input.value='';syncComposer();pageBefore=null;previousPages=[];await refreshChat();history.scrollTop=history.scrollHeight;}));
const sendFile=btn('Send attachment',()=>run(async()=>{
const t=active?.id,file=attachment.files?.[0];if(!t||!file||!active.connected||active.blocked||!saved[t])return;
if(!Object.hasOwn(types,file.type)||file.size<1||file.size>950000){info.textContent='Choose a supported file smaller than 950 KB';return;}
if(!confirm('Send this file? It will remain in chat until deleted.'))return;
const k=await key(t),iv=crypto.getRandomValues(new Uint8Array(12)),hi=crypto.getRandomValues(new Uint8Array(12));
const meta={veilFile:1,name:file.name.slice(0,100),type:file.type,size:file.size};
const payload=await crypto.subtle.encrypt({name:'AES-GCM',iv,additionalData:enc.encode(t+':file')},k,await file.arrayBuffer());
const header=await crypto.subtle.encrypt({name:'AES-GCM',iv:hi,additionalData:enc.encode(t)},k,enc.encode(JSON.stringify(meta)));
if(active?.id!==t||home.hidden)return;
await api(session,'friend-file','send',{thread:t,nonce:hex(iv),payload:b64(payload),header:b64(header),headerNonce:hex(hi)});
attachment.value='';pageBefore=null;previousPages=[];await refreshChat();history.scrollTop=history.scrollHeight;
}));
const earlier=btn('Older messages',()=>run(async()=>{if(!active||!lastRows.length)return;const first=lastRows[0].id;const rows=await req('read',{thread:active.id,before:first});if(!rows.length){info.textContent='No older messages';return;}previousPages.push(pageBefore);pageBefore=first;fingerprint='';await refreshChat();history.scrollTop=0;}));
const newer=btn('Newer messages',()=>run(async()=>{if(!previousPages.length)return;pageBefore=previousPages.pop();fingerprint='';await refreshChat();}));
const back=btn('Back to chats',()=>{cancelVoice();window.__veilEndFriendCall?.();active=null;older=[];lastRows=[];pageBefore=null;previousPages=[];history.replaceChildren();input.value='';attachment.value='';showMessengerView('list');clearPeer();});
const block=btn('Block friend',()=>run(async()=>{if(active&&confirm('Block this conversation? This cannot be undone in this beta.')){await req('block',{thread:active.id});await refreshInbox();await refreshChat();await refreshPeer();}}));
const notifications=btn('Enable message notifications',()=>run(async()=>{notify('enable',{token:session.token});info.textContent='Allow Android notifications when prompted. Background delivery is periodic, not instant.';}));
const disable=btn('Disable notifications',()=>{notify('disable');info.textContent='Notification disable requested';});const settings=btn('Notification settings / test',()=>notify('settings'));
// Foreground-only, consent-based friend audio and video calls.
const callPanel=el('details'),callTitle=el('summary','Audio & video calls · beta'),callInfo=el('p','Calls disabled'),remoteAudio=el('audio');
remoteAudio.autoplay=true;remoteAudio.hidden=true;
const videoStage=el('div'),remoteVideo=el('video'),localVideo=el('video');
videoStage.hidden=true;videoStage.style.cssText='position:relative;aspect-ratio:4/3;min-height:180px;background:#0d0d16;border-radius:16px;overflow:hidden';
for(const video of [remoteVideo,localVideo]){video.autoplay=true;video.playsInline=true;video.muted=true;}
remoteVideo.style.cssText='position:absolute;inset:0;width:100%;height:100%;object-fit:contain';
localVideo.style.cssText='position:absolute;right:10px;bottom:10px;width:29%;height:32%;object-fit:cover;border:1px solid #b5a0ff;border-radius:12px;background:#211e30';
videoStage.append(remoteVideo,localVideo);
let expandedCall=false;
function compactCall(){expandedCall=false;callPanel.style.cssText='';expandCall.textContent='Expand video';}
const expandCall=btn('Expand video',()=>{if(!call||call.mode!=='video')return;if(expandedCall){compactCall();return;}expandedCall=true;callPanel.open=true;callPanel.style.cssText='position:fixed;inset:0;z-index:9999;overflow:auto;background:#101018;padding:16px';expandCall.textContent='Exit expanded view';});
let callEnabled=false,call=null,callSeen=new Set(),callPolling=false,callThread=null;
const enableCall=btn('Enable calls',()=>{if(callEnabled){endFriendCall('Calls disabled',true);callEnabled=false;drawCall();return;}if(!active?.connected||active.blocked||!saved[active.id]||typeof RTCPeerConnection==='undefined'||!navigator.mediaDevices?.getUserMedia)return;if(!confirm('Direct calls may reveal your IP address. Both friends must open this chat and enable calls. Continue?'))return;callEnabled=true;callThread=active.id;callSeen.clear();callInfo.textContent='Ready for calls';drawCall();});
async function dialFriend(mode){if(!callEnabled||call||!availableCall()||window.__veilVoiceActive||window.__veilCallActive)return;if(!confirm(mode==='video'?'Video call this friend? Camera and microphone will be requested only after acceptance. Direct calls may expose your IP address.':'Call this friend? Microphone is used after they accept.'))return;const x=makeCall(hex(crypto.getRandomValues(new Uint8Array(16))),'outgoing',mode);call=x;callInfo.textContent='Calling…';drawCall();deadline(x);try{await callSignal(x,'invite');}catch{if(call===x)endFriendCall('Call invitation failed');}}
const dialCall=btn('Audio call',()=>dialFriend('audio')),dialVideo=btn('Video call',()=>dialFriend('video'));
const acceptCall=btn('Accept',async()=>{const x=call;if(!x||x.state!=='ringing'||window.__veilVoiceActive||!availableCall()||!confirm(x.mode==='video'?'Accept this video call? Your camera and microphone will be requested; your live video may be visible to your friend.':'Accept this audio call and allow microphone access?'))return;x.state='waiting_offer';callInfo.textContent='Accepted · connecting';drawCall();deadline(x);try{await callSignal(x,'accept');}catch{if(call===x)endFriendCall('Acceptance failed');}});
const rejectCall=btn('Decline',()=>endFriendCall('Call declined',true)),hangupCall=btn('End call',()=>endFriendCall('Call ended',true));
const muteCall=btn('Mute',()=>{if(!call?.stream)return;const tracks=call.stream.getAudioTracks(),next=!tracks[0]?.enabled;tracks.forEach(t=>t.enabled=next);muteCall.textContent=next?'Mute':'Unmute';});
const speakerCall=btn('Play call audio',()=>remoteAudio.play().catch(()=>{}));
const cameraCall=btn('Pause camera',()=>changeFriendCamera(false)),flipCall=btn('Switch camera',()=>changeFriendCamera(true));
callPanel.append(callTitle,callInfo,enableCall,dialCall,dialVideo,acceptCall,rejectCall,videoStage,muteCall,cameraCall,flipCall,expandCall,hangupCall,speakerCall,remoteAudio);
function availableCall(){return !!(session&&active?.id===callThread&&active.connected&&!active.blocked&&saved[callThread]&&!home.hidden&&panel.open&&!threadView.hidden&&!document.hidden);}
function validCall(x){return call===x&&availableCall()&&saved[x.thread]?.code===x.code&&session.token===x.token;}
function makeCall(id,state,mode='audio'){return{id,state,mode,facing:'user',switching:false,videoSender:null,thread:callThread,code:saved[callThread].code,token:session.token,pc:null,stream:null,timer:null};}
function drawCall(){enableCall.textContent=callEnabled?'Disable calls':'Enable calls';dialCall.hidden=dialVideo.hidden=!callEnabled||!!call;const video=call?.mode==='video'&&!!call?.videoSender;videoStage.hidden=cameraCall.hidden=flipCall.hidden=expandCall.hidden=!video;acceptCall.hidden=rejectCall.hidden=call?.state!=='ringing';muteCall.hidden=!call?.stream;hangupCall.hidden=!call;speakerCall.hidden=!call?.pc;window.__veilFriendCallActive=!!call;}
async function callSignal(x,type,sdp){const k=await crypto.subtle.importKey('raw',await crypto.subtle.digest('SHA-256',enc.encode('VEIL friends encryption v1:'+x.code+':'+x.thread)),{name:'AES-GCM'},false,['encrypt','decrypt']);const iv=crypto.getRandomValues(new Uint8Array(12));const payload=await crypto.subtle.encrypt({name:'AES-GCM',iv,additionalData:enc.encode(x.thread+':call')},k,enc.encode(JSON.stringify({id:x.id,type:x.mode==='video'?'video_'+type:type,...(sdp?{sdp}:{})})));if(type!=='end'&&!validCall(x))throw Error('Call changed');await api({token:x.token},'friend-call','send',{thread:x.thread,nonce:hex(iv),ciphertext:b64(payload)});}
function deadline(x,ms=45000){clearTimeout(x.timer);x.timer=setTimeout(()=>{if(call===x)endFriendCall('Call timed out',true);},ms);}
function endFriendCall(t,notifyPeer=false){const x=call;call=null;if(x){clearTimeout(x.timer);if(x.pc){x.pc.ontrack=null;x.pc.onconnectionstatechange=null;try{x.pc.close()}catch{}}x.stream?.getTracks().forEach(track=>track.stop());if(notifyPeer)callSignal(x,'end').catch(()=>{});}remoteAudio.pause();remoteAudio.srcObject=null;remoteVideo.srcObject=null;localVideo.srcObject=null;compactCall();cameraCall.textContent='Pause camera';muteCall.textContent='Mute';callInfo.textContent=t;drawCall();}
window.__veilEndFriendCall=()=>{endFriendCall('Calls disabled',true);callEnabled=false;callThread=null;callSeen.clear();drawCall();};
function cameraConstraints(facing){return {facingMode:{ideal:facing},width:{ideal:640},height:{ideal:480},frameRate:{ideal:15,max:24}};}
async function prepareCall(x){const stream=await navigator.mediaDevices.getUserMedia({audio:true,video:x.mode==='video'?cameraConstraints(x.facing):false});if(!validCall(x)){stream.getTracks().forEach(t=>t.stop());throw Error('Cancelled');}x.stream=stream;const pc=new RTCPeerConnection({iceServers:[{urls:'stun:stun.l.google.com:19302'}]});x.pc=pc;stream.getTracks().forEach(t=>{const sender=pc.addTrack(t,stream);if(t.kind==='video')x.videoSender=sender;});if(x.mode==='video')localVideo.srcObject=stream;pc.ontrack=e=>{if(!validCall(x))return;if(e.track.kind==='audio'){remoteAudio.srcObject=new MediaStream([e.track]);remoteAudio.play().catch(()=>{callInfo.textContent='Tap Play call audio';});}else if(x.mode==='video'&&e.track.kind==='video'){remoteVideo.srcObject=new MediaStream([e.track]);remoteVideo.play().catch(()=>{callInfo.textContent='Video playback unavailable';});}};pc.onconnectionstatechange=()=>{if(call!==x)return;const state=pc.connectionState;if(state==='connected'){clearTimeout(x.timer);x.state='connected';callInfo.textContent=x.mode==='video'?'Video call connected':'Audio call connected';drawCall();}else if(state==='failed'||state==='closed'){endFriendCall('Direct connection unavailable',true);}else if(state==='disconnected'){callInfo.textContent='Connection interrupted';deadline(x,12000);}};drawCall();return pc;}
async function gatherCall(pc){if(pc.iceGatheringState==='complete')return;await new Promise(resolve=>{let timer;const done=()=>{clearTimeout(timer);pc.removeEventListener('icegatheringstatechange',check);resolve();};const check=()=>{if(pc.iceGatheringState==='complete')done();};timer=setTimeout(done,8000);pc.addEventListener('icegatheringstatechange',check);check();});}
async function receiveCall(m,row){if(!/^[a-f0-9]{32}$/.test(m?.id||'')||typeof m.type!=='string')return;const mode=m.type.startsWith('video_')?'video':'audio';m={...m,type:mode==='video'?m.type.slice(6):m.type};if(!['invite','accept','offer','answer','end'].includes(m.type))return;if(m.type==='invite'){if(call||window.__veilVoiceActive||window.__veilCallActive||Date.now()-Date.parse(row.created_at)>30000)return;call=makeCall(m.id,'ringing',mode);callPanel.open=true;callInfo.textContent='Incoming '+mode+' call';drawCall();deadline(call,30000);return;}const x=call;if(!x||x.id!==m.id||x.mode!==mode||!validCall(x))return;if(m.type==='end'){endFriendCall('Other participant ended the call');return;}try{
if(m.type==='accept'&&x.state==='outgoing'){x.state='negotiating';deadline(x);const pc=await prepareCall(x);await pc.setLocalDescription(await pc.createOffer());await gatherCall(pc);if(!validCall(x))return;x.state='waiting_answer';await callSignal(x,'offer',pc.localDescription.sdp);}
else if(m.type==='offer'&&x.state==='waiting_offer'&&typeof m.sdp==='string'&&m.sdp.length<20000&&(x.mode==='video'?/(^|\r?\n)m=video /i.test(m.sdp):!/(^|\r?\n)m=video /i.test(m.sdp))){x.state='negotiating';deadline(x);const pc=await prepareCall(x);await pc.setRemoteDescription({type:'offer',sdp:m.sdp});await pc.setLocalDescription(await pc.createAnswer());await gatherCall(pc);if(validCall(x))await callSignal(x,'answer',pc.localDescription.sdp);}
else if(m.type==='answer'&&x.state==='waiting_answer'&&typeof m.sdp==='string'&&m.sdp.length<20000&&(x.mode==='video'?/(^|\r?\n)m=video /i.test(m.sdp):!/(^|\r?\n)m=video /i.test(m.sdp))){x.state='negotiating';await x.pc.setRemoteDescription({type:'answer',sdp:m.sdp});}
}catch{if(call===x)endFriendCall('Call failed or media permission denied',true);}}
async function changeFriendCamera(switchFacing){
 const x=call;if(!x||!validCall(x)||x.mode!=='video'||!x.videoSender||x.switching||x.state!=='connected')return;
 x.switching=true;cameraCall.disabled=flipCall.disabled=true;let candidate=null;
 try{const old=x.videoSender.track;
 if(old){old.stop();x.stream.removeTrack(old);localVideo.srcObject=null;cameraCall.textContent='Resume camera';await x.videoSender.replaceTrack(null);if(!validCall(x))return;}
 if(old&&!switchFacing)return;
 if(switchFacing)x.facing=x.facing==='user'?'environment':'user';
 const fresh=await navigator.mediaDevices.getUserMedia({audio:false,video:cameraConstraints(x.facing)});
 candidate=fresh.getVideoTracks()[0];if(!candidate||!validCall(x)){fresh.getTracks().forEach(t=>t.stop());return;}
 await x.videoSender.replaceTrack(candidate);
 if(!validCall(x)){candidate.stop();return;}
 x.stream.addTrack(candidate);localVideo.srcObject=new MediaStream([candidate]);cameraCall.textContent='Pause camera';candidate=null;
 }catch{candidate?.stop();if(call===x)callInfo.textContent='Camera unavailable · audio may continue';}
 finally{x.switching=false;cameraCall.disabled=flipCall.disabled=false;}
}
callPanel.addEventListener('toggle',()=>{if(!callPanel.open&&call)window.__veilEndFriendCall();});
let callFailures=0;
async function pollCall(){if(!callEnabled)return;if(!availableCall()){window.__veilEndFriendCall();return;}if(callPolling)return;callPolling=true;const thread=callThread,token=session.token;try{const k=await key(thread),{data}=await api({token},'friend-call','read',{thread});if(!callEnabled||callThread!==thread||!availableCall())return;callFailures=0;for(const row of data){if(callSeen.has(row.id))continue;callSeen.add(row.id);if(callSeen.size>200)callSeen.delete(callSeen.values().next().value);try{const raw=await crypto.subtle.decrypt({name:'AES-GCM',iv:unhex(row.nonce),additionalData:enc.encode(thread+':call')},k,bytes(row.ciphertext));if(!availableCall()||callThread!==thread)break;await receiveCall(JSON.parse(dec.decode(raw)),row);}catch{}}}catch{if(++callFailures>=3&&call)endFriendCall('Call signaling unavailable',true);}finally{callPolling=false;}}
setInterval(pollCall,4000);
document.addEventListener('visibilitychange',()=>{if(document.hidden)window.__veilEndFriendCall();});
window.addEventListener('pagehide',()=>window.__veilEndFriendCall());
drawCall();
// Friends profile, presence and mobile-first dedicated messenger screen.
const screen=el('div'),toolbar=el('div'),viewTitle=el('strong','VEIL · Friends'),listView=el('div'),profileView=el('div'),peerBar=el('div'),peerAvatar=el('img'),peerDetail=el('div');
const profileNotice=el('p','Profile and presence are optional. These fields are stored on the server, not end-to-end encrypted. Only connected, unblocked friends can view shared fields. Do not include sensitive information.');
const myName=el('input'),myAbout=el('textarea'),myStatus=el('textarea'),myPhoto=el('input'),myPreview=el('img'),shareProfile=el('input'),sharePresence=el('input');
myName.maxLength=40;myName.placeholder='Display name';myAbout.maxLength=140;myAbout.placeholder='About';myAbout.rows=2;myStatus.maxLength=240;myStatus.placeholder='Text status · 24 hours';myStatus.rows=3;myPhoto.type='file';myPhoto.accept='image/jpeg,image/png,image/webp';shareProfile.type=sharePresence.type='checkbox';
function labeled(title,control){const label=el('label');label.style.cssText='display:block;margin:10px 0';label.append(el('span',title),control);return label;}
function checkboxLabel(title,control){const label=el('label');label.style.cssText='display:flex;align-items:center;gap:10px;margin:12px 0';control.style.cssText='width:auto;flex:none';label.append(control,el('span',title));return label;}
let viewMode='list',photoChange=undefined,previewUrl=null,peerUrl=null,peerGeneration=0,profileGeneration=0,profileReady=false,profileSharing=false,presenceSharing=false,profileLoading=false;
function releasePhoto(img,url){img.removeAttribute('src');img.hidden=true;if(url)URL.revokeObjectURL(url);}
function setPhoto(img,base64,old){releasePhoto(img,old);if(typeof base64!=='string'||!base64)return null;try{const raw=bytes(base64);if(raw.length>16384||raw[0]!==255||raw[1]!==216)return null;const url=URL.createObjectURL(new Blob([raw],{type:'image/jpeg'}));img.src=url;img.hidden=false;return url;}catch{return null;}}
myPreview.alt='Your profile photo';myPreview.hidden=true;myPreview.style.cssText='width:84px;height:84px;object-fit:cover;border-radius:50%;background:#342b4d';
peerAvatar.alt='Friend profile photo';peerAvatar.hidden=true;peerAvatar.style.cssText='width:48px;height:48px;object-fit:cover;border-radius:50%;flex:none';peerBar.style.cssText='display:flex;gap:10px;align-items:center;padding:6px 0';peerDetail.style.cssText='flex:1;white-space:pre-wrap;overflow-wrap:anywhere;font-size:13px;color:#c4bcd3';peerBar.append(peerAvatar,peerDetail);
function clearPeer(){peerGeneration++;peerUrl=setPhoto(peerAvatar,null,peerUrl);peerDetail.textContent='';}
async function profileRequest(action,extra={}){return (await api(session,'friend-profile',action,extra)).data;}
async function refreshPeer(){const t=active?.id;if(!t||viewMode!=='chat'||!active.connected||active.blocked||!panel.open){clearPeer();return;}const g=++peerGeneration;try{const p=await profileRequest('peer',{thread:t});if(g!==peerGeneration||active?.id!==t||viewMode!=='chat'||!panel.open)return;peerDetail.textContent=[p.name,p.online===true?'Online':p.presence_shared&&p.last_seen?'Last seen '+new Date(p.last_seen).toLocaleString():p.presence_shared?'Offline':'',p.about,p.status?'Status: '+p.status:''].filter(Boolean).join('\n');peerUrl=setPhoto(peerAvatar,p.photo,peerUrl);}catch{if(g===peerGeneration)clearPeer();}}
async function loadProfile(){const g=++profileGeneration;profileReady=false;saveProfile.disabled=true;try{const p=await profileRequest('self');if(g!==profileGeneration||viewMode!=='profile')return;myName.value=p.name||'';myAbout.value=p.about||'';myStatus.value=p.status||'';shareProfile.checked=p.share_profile===true;sharePresence.checked=p.share_presence===true;profileSharing=shareProfile.checked;presenceSharing=sharePresence.checked;photoChange=undefined;myPhoto.value='';previewUrl=setPhoto(myPreview,p.photo,previewUrl);profileReady=true;info.textContent='Profile loaded';}finally{saveProfile.disabled=!profileReady;}}
myPhoto.onchange=async()=>{const file=myPhoto.files?.[0];if(!file||!profileReady)return;const g=profileGeneration;profileLoading=true;saveProfile.disabled=true;let bitmap=null;try{if(!['image/jpeg','image/png','image/webp'].includes(file.type)||file.size>8000000)throw Error('Unsupported image');bitmap=await createImageBitmap(file);const canvas=el('canvas');canvas.width=canvas.height=128;const ctx=canvas.getContext('2d');ctx.fillStyle='#ffffff';ctx.fillRect(0,0,128,128);const side=Math.min(bitmap.width,bitmap.height);ctx.drawImage(bitmap,(bitmap.width-side)/2,(bitmap.height-side)/2,side,side,0,0,128,128);let blob=await new Promise(r=>canvas.toBlob(r,'image/jpeg',0.75));if(!blob||blob.size>16384)blob=await new Promise(r=>canvas.toBlob(r,'image/jpeg',0.45));if(!blob||blob.size>16384)throw Error('Photo too large');const value=b64(await blob.arrayBuffer());if(g!==profileGeneration||viewMode!=='profile')return;photoChange=value;previewUrl=setPhoto(myPreview,value,previewUrl);info.textContent='Photo ready. Save profile to apply.';}catch{if(g===profileGeneration)info.textContent='Choose a supported photo smaller than 8 MB.';}finally{bitmap?.close();profileLoading=false;saveProfile.disabled=!profileReady;}};
const removePhoto=btn('Remove photo',()=>{if(!profileReady||profileLoading)return;photoChange='';myPhoto.value='';previewUrl=setPhoto(myPreview,null,previewUrl);});
const saveProfile=btn('Save profile',()=>run(async()=>{if(!profileReady||profileLoading||viewMode!=='profile')return;await profileRequest('update',{name:myName.value.trim(),about:myAbout.value.trim(),status:myStatus.value.trim(),shareProfile:shareProfile.checked,sharePresence:sharePresence.checked,...(photoChange!==undefined?{photo:photoChange}:{})});photoChange=undefined;profileSharing=shareProfile.checked;presenceSharing=sharePresence.checked;if(presenceSharing)await profileRequest('heartbeat');info.textContent='Profile saved';}));
saveProfile.disabled=true;
const profileBack=btn('Back to chats',()=>{if(photoChange!==undefined&&!confirm('Discard unsaved photo changes?'))return;showMessengerView('list');});
profileView.append(profileBack,el('h3','My profile'),profileNotice,myPreview,myPhoto,removePhoto,labeled('Display name',myName),labeled('About',myAbout),labeled('24-hour status',myStatus),checkboxLabel('Share profile with connected friends',shareProfile),checkboxLabel('Share online and last seen with connected friends',sharePresence),saveProfile);
// Dedicated chat-first interface, scoped to the Friends screen.
function icon(name){const paths={back:'M19 12H5m7-7-7 7 7 7',chat:'M21 11.5a8.4 8.4 0 0 1-.9 3.8A8.5 8.5 0 0 1 12.5 20a8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7a8.4 8.4 0 0 1-.9-3.8A8.5 8.5 0 0 1 12.5 3a8.5 8.5 0 0 1 8.5 8.5Z',status:'M12 3a9 9 0 1 0 9 9M12 7a5 5 0 1 0 5 5M17 3v4m-2-2h4',phone:'M22 16.9v3a2 2 0 0 1-2.2 2A19.8 19.8 0 0 1 3.1 5.2 2 2 0 0 1 5.1 3h3a2 2 0 0 1 2 1.7l.5 2.8a2 2 0 0 1-.6 2.1l-1.3 1.3a16 16 0 0 0 4.4 4.4l1.3-1.3a2 2 0 0 1 2.1-.6l2.8.5a2 2 0 0 1 1.7 2Z',user:'M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z',plus:'M12 5v14M5 12h14',search:'M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16Zm10 2-4.5-4.5',more:'M12 5h.01M12 12h.01M12 19h.01',video:'M15 10l6-4v12l-6-4M3 5h12v14H3z',clip:'M21 11.5 11 21a5 5 0 0 1-7-7L14.5 3.5a3.5 3.5 0 0 1 5 5L9 19a2 2 0 0 1-3-3l9-9',mic:'M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3Zm-7 9v2a7 7 0 0 0 14 0v-2M12 19v4M8 23h8',send:'M22 2 9 15M22 2l-7 20-6-7-7-6 20-7Z',shield:'M12 2l8 4v6c0 5-3 8-8 10-5-2-8-5-8-10V6l8-4zM9 12l2 2 4-4'};
const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');svg.setAttribute('viewBox','0 0 24 24');svg.setAttribute('width','23');svg.setAttribute('height','23');svg.setAttribute('fill','none');svg.setAttribute('stroke','currentColor');svg.setAttribute('stroke-width',name==='more'?'3':'1.8');svg.setAttribute('stroke-linecap','round');svg.setAttribute('stroke-linejoin','round');svg.setAttribute('aria-hidden','true');const p=document.createElementNS(svg.namespaceURI,'path');p.setAttribute('d',paths[name]||paths.more);svg.append(p);return svg;}
function iconize(button,name,label){button.replaceChildren(icon(name));button.setAttribute('aria-label',label);button.title=label;button.classList.add('vf-icon');return button;}
function iconButton(name,label,fn){return iconize(btn(label,fn),name,label);}
const statusView=el('div'),callsView=el('div'),bottomNav=el('nav'),settingsView=el('details');
const profileBtn=btn('You',()=>run(async()=>{cancelVoice();window.__veilEndFriendCall?.();active=null;showMessengerView('profile');await loadProfile();}));
const chatTab=btn('Chats',()=>{back.click();showMessengerView('list');});
const statusTab=btn('Updates',()=>run(async()=>{back.click();showMessengerView('status');await refreshStatuses();}));
const callsTab=btn('Calls',()=>{back.click();showMessengerView('calls');renderCallList();});
const closeMessenger=btn('Anonymous chat',()=>{cancelVoice();window.__veilEndFriendCall?.();active=null;clearPeer();panel.open=false;});
const tabs=[[chatTab,'chat','Chats','list'],[statusTab,'status','Updates','status'],[callsTab,'phone','Calls','calls'],[profileBtn,'user','You','profile']];
for(const [button,name,label] of tabs){const chip=el('span');chip.className='vf-tab-icon';chip.append(icon(name));button.replaceChildren(chip,el('small',label));button.className='vf-tab';bottomNav.append(button);}
const statusFeed=el('div'),statusRefresh=btn('Refresh updates',()=>run(refreshStatuses)),myUpdate=btn('Add / edit my status',()=>profileBtn.click());
statusView.append(el('h2','Updates'),myUpdate,statusRefresh,statusFeed,el('p','Text updates are visible for 24 hours when your friend shares their profile.'));
let updatesGeneration=0;
async function refreshStatuses(){const g=++updatesGeneration;statusFeed.textContent='Loading recent friends…';const rows=await req('inbox');const targets=rows.filter(t=>t.connected&&!t.blocked).slice(0,20);const results=await Promise.allSettled(targets.map(t=>profileRequest('peer',{thread:t.id})));if(g!==updatesGeneration||viewMode!=='status'||!panel.open)return;statusFeed.replaceChildren();for(let i=0;i<results.length;i++){const r=results[i];if(r.status!=='fulfilled'||!r.value.status)continue;const t=targets[i],item=el('div'),name=saved[t.id]?.name||r.value.name||'Friend';item.className='vf-update-card';item.append(el('strong',name),el('p',r.value.status));statusFeed.append(item);}if(!statusFeed.children.length)statusFeed.append(el('p','No shared text updates among your recent friends.'));}
const callList=el('div');
function renderCallList(){callList.replaceChildren();const available=threads.filter(t=>t.connected&&!t.blocked);for(const t of available){const name=saved[t.id]?.name||'Friend';const row=btn(name,()=>run(async()=>{active=t;pageBefore=null;previousPages=[];fingerprint='';caption.textContent=name;showMessengerView('chat');clearPeer();await refreshChat();await refreshPeer();callPanel.open=true;}));row.classList.add('vf-call-row');row.prepend(icon('phone'));callList.append(row);}if(!available.length)callList.append(el('p','Connect with a friend to make calls.'));}
callsView.append(el('h2','Calls'),el('p','Choose a friend to open their chat and enable a call. Call history is not yet available.'),callList);
settingsView.append(el('summary','Notifications & privacy'),note,notifications,disable,settings,closeMessenger);profileView.append(settingsView);
const quickMenu=el('details');const menuLabel=el('summary');menuLabel.setAttribute('aria-label','More options');menuLabel.append(icon('more'));quickMenu.append(menuLabel,join,btn('Refresh chats',()=>run(refreshInbox)),btn('Anonymous mode',()=>closeMessenger.click()));quickMenu.className='vf-quick-menu';
const actions=el('div');actions.className='vf-search-wrap';actions.append(icon('search'),search);
const emptyIntro=el('div');emptyIntro.className='vf-intro';emptyIntro.append(icon('shield'),el('small','Your private conversations stay here.'));
const fab=iconButton('plus','New friend / invite',()=>create.click());fab.classList.add('vf-fab');
listView.append(actions,inbox,emptyIntro,fab);
toolbar.className='vf-toolbar';viewTitle.textContent='VEIL';toolbar.append(viewTitle,quickMenu);
const header=el('div');header.className='vf-chat-header';iconize(back,'back','Back to chats');
const peerName=el('div');peerName.className='vf-peer-name';peerName.append(caption,peerBar);caption.style.cssText='margin:0;overflow-wrap:anywhere';peerBar.style.cssText='display:flex;gap:6px;align-items:center';peerAvatar.style.cssText='width:28px;height:28px;object-fit:cover;border-radius:50%;flex:none';peerDetail.style.cssText='font-size:11px;line-height:1.3;max-height:46px;overflow:auto;overflow-wrap:anywhere';
const audioShortcut=iconButton('phone','Audio call',()=>{callPanel.open=true;if(!callEnabled){enableCall.click();if(!callEnabled)return;}dialFriend('audio');});
const videoShortcut=iconButton('video','Video call',()=>{callPanel.open=true;if(!callEnabled){enableCall.click();if(!callEnabled)return;}dialFriend('video');});
const chatMenu=el('details');chatMenu.className='vf-quick-menu';const chatMore=el('summary');chatMore.setAttribute('aria-label','Chat options');chatMore.append(icon('more'));chatMenu.append(chatMore,block);
header.append(back,peerName,videoShortcut,audioShortcut,chatMenu);
const pages=el('div');pages.className='vf-pages';pages.append(earlier,newer);
const composer=el('div'),composerField=el('div');composer.className='vf-composer';composerField.className='vf-composer-field';input.rows=1;input.style.cssText='flex:1;min-width:0;resize:none;margin:0';iconize(send,'send','Send message');iconize(recordVoice,'mic','Record voice message');recordVoice.classList.add('vf-round');send.classList.add('vf-round');
const mediaTools=el('details');mediaTools.className='vf-media-tools';mediaTools.append(el('summary','Send photo, video or document'),attachment,sendFile);const attachShortcut=iconButton('clip','Attach a file',()=>{if(!active?.connected||active.blocked)return;mediaTools.open=true;attachment.click();});
composerField.append(input,attachShortcut);composer.append(composerField,send,recordVoice);
function syncComposer(){send.hidden=!input.value.trim();recordVoice.hidden=!!input.value.trim();if(typeof VeilFriendVoice==='undefined')recordVoice.hidden=true;}
input.addEventListener('input',syncComposer);
input.addEventListener('keydown',e=>{if(e.key==='Enter'&&!e.shiftKey&&!e.isComposing){e.preventDefault();if(!send.disabled&&input.value.trim())send.click();}});
attachment.addEventListener('change',()=>{if(attachment.files?.length){mediaTools.open=true;info.textContent='Attachment selected. Tap Send attachment.';}});
threadView.append(header,callPanel,inviteBox,pages,history,mediaTools,composer);
history.className='vf-history';history.style.cssText='';
screen.className='vf-screen';listView.className='vf-list';profileView.className='vf-section';statusView.className='vf-section';callsView.className='vf-section';bottomNav.className='vf-nav';info.className='vf-info';info.setAttribute('role','status');
screen.append(toolbar,info,listView,threadView,profileView,statusView,callsView,bottomNav);panel.append(screen);
const entry=btn('Open VEIL Messenger',()=>{if(!home.hidden){panel.open=true;}});home.prepend(entry);document.body.append(panel);
const style=el('style');style.textContent=`
#veil-friends-messenger{display:none;--vf-bg:#f7f9f8;--vf-ink:#172b29;--vf-accent:#176c57;--vf-soft:#d9f3e7;--vf-line:#e4ebe7;color:var(--vf-ink);font-family:system-ui,sans-serif;text-align:left}
#veil-friends-messenger[open]{display:flex!important;position:fixed!important;inset:0!important;height:100dvh;width:100%!important;max-width:none!important;max-height:none!important;z-index:8000!important;margin:0!important;padding:0!important;border:0!important;border-radius:0!important;background:var(--vf-bg)!important;box-sizing:border-box!important;overflow:hidden!important;flex-direction:column}
#veil-friends-messenger *{box-sizing:border-box;min-width:0}
#veil-friends-messenger [hidden]{display:none!important}
#veil-friends-messenger>summary{display:none!important}
#veil-friends-messenger .vf-screen{display:flex;flex:1;min-height:0;flex-direction:column;overflow:hidden;background:var(--vf-bg)}
#veil-friends-messenger button,#veil-friends-messenger .secondary{font:inherit;background:#e7eeea;color:var(--vf-ink);border:0;border-radius:12px;padding:10px 12px;margin:0;min-height:40px;box-shadow:none;cursor:pointer}
#veil-friends-messenger button:disabled{opacity:.45;cursor:default}
#veil-friends-messenger button.vf-icon{display:grid;place-items:center;padding:8px;min-width:42px;height:42px;width:42px;border-radius:50%;background:transparent;color:var(--vf-ink);flex:none}
#veil-friends-messenger input:not([type=checkbox]),#veil-friends-messenger textarea{font:inherit;color:var(--vf-ink);background:white;border:1px solid var(--vf-line);border-radius:14px;padding:12px;width:100%;outline:none}
#veil-friends-messenger input::placeholder,#veil-friends-messenger textarea::placeholder{color:#667671}
#veil-friends-messenger .vf-toolbar{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:16px 18px 10px;background:var(--vf-bg)}
#veil-friends-messenger .vf-toolbar strong{font-size:29px;letter-spacing:-1px;color:#135b4a}
#veil-friends-messenger .vf-info{font-size:12px;color:#526a62;margin:0;padding:4px 18px;white-space:normal}
#veil-friends-messenger .vf-list,#veil-friends-messenger .vf-section{position:relative;flex:1;min-height:0;overflow:auto;padding:8px 16px 92px}
#veil-friends-messenger .vf-section h2{font-size:24px;margin:12px 0 18px}
#veil-friends-messenger .vf-section p{font-size:14px;line-height:1.5;color:#50635e}
#veil-friends-messenger .vf-section button{margin:5px 4px 5px 0}
#veil-friends-messenger .vf-search-wrap{display:flex;align-items:center;gap:10px;background:#e9efec;border-radius:28px;padding:0 14px;margin:4px 0 14px;color:#526a62}
#veil-friends-messenger .vf-search-wrap input{background:transparent;border:0;padding:13px 0}
#veil-friends-messenger .vf-chat-row{display:flex!important;align-items:center;gap:12px;padding:13px 0!important;background:transparent!important;border-bottom:1px solid var(--vf-line)!important;color:var(--vf-ink)!important;border-radius:0!important;min-height:76px}
#veil-friends-messenger .vf-avatar{background:#dcebe4!important;color:#176c57!important;width:50px!important;height:50px!important;font-size:19px}
#veil-friends-messenger .vf-row-detail{flex:1;min-width:0;text-align:left}
#veil-friends-messenger .vf-row-detail strong{display:block;font-size:16px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
#veil-friends-messenger .vf-row-detail small{color:#62736d!important;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-size:13px}
#veil-friends-messenger .vf-row-meta{display:flex;flex-direction:column;align-items:flex-end;gap:6px;color:#61746d;font-size:12px;flex:none}
#veil-friends-messenger .vf-count{background:#16815f;color:white;border-radius:99px;min-width:20px;text-align:center;padding:3px 6px;font-size:11px}
#veil-friends-messenger .vf-fab{position:sticky;display:grid!important;left:calc(100% - 56px);bottom:0;margin-top:16px!important;width:56px!important;height:56px!important;border-radius:18px!important;background:#176c57!important;color:white!important;box-shadow:0 5px 18px #173c3033!important}
#veil-friends-messenger .vf-intro{display:flex;justify-content:center;align-items:center;gap:8px;padding:28px 0;color:#62736d;font-size:12px}
#veil-friends-messenger .vf-intro svg{width:16px;height:16px}
#veil-friends-messenger .vf-nav{display:flex;justify-content:space-around;gap:4px;flex:none;padding:8px 4px max(10px,env(safe-area-inset-bottom));border-top:1px solid var(--vf-line);background:#f7f9f8}
#veil-friends-messenger .vf-tab{display:flex;flex-direction:column;align-items:center;gap:3px;flex:1;background:transparent;border-radius:0;font-size:12px;padding:0}
#veil-friends-messenger .vf-tab-icon{display:grid;place-items:center;width:60px;height:32px;border-radius:20px;color:#435a52}
#veil-friends-messenger .vf-tab.active .vf-tab-icon{background:#d3f0e0;color:#135b4a}
#veil-friends-messenger .vf-tab.active small{font-weight:700;color:#135b4a}
#veil-friends-messenger .vf-chat-header{display:flex;align-items:center;gap:4px;padding:8px;background:#f7f9f8;border-bottom:1px solid var(--vf-line);flex:none}
#veil-friends-messenger .vf-peer-name{flex:1;min-width:0}
#veil-friends-messenger .vf-peer-name h3{font-size:17px;white-space:nowrap;text-overflow:ellipsis;overflow:hidden}
#veil-friends-messenger .vf-peer-name div{color:#526a62!important}
#veil-friends-messenger .vf-history{flex:1;min-height:80px;overflow:auto;display:flex;flex-direction:column;gap:5px;padding:12px 10px;background-color:#edf0e9;background-image:radial-gradient(#77988d19 1px,transparent 1px);background-size:18px 18px}
#veil-friends-messenger .vf-bubble{position:relative;max-width:86%!important;min-width:70px;border-radius:10px!important;padding:9px 12px!important;color:#172b29!important;box-shadow:0 1px 2px #183c2517;font-size:15px;line-height:1.4}
#veil-friends-messenger .vf-own{background:#d4f4e2!important;border-top-right-radius:2px!important}
#veil-friends-messenger .vf-peer{background:white!important;border-top-left-radius:2px!important}
#veil-friends-messenger .vf-bubble small{display:block;text-align:right;font-size:10px;color:#61746d;padding-top:4px}
#veil-friends-messenger .vf-message-menu{float:right;font-size:18px;min-height:24px;padding:0 6px;background:transparent;color:#526a62}
#veil-friends-messenger .vf-day{align-self:center;background:#e0ebe4;color:#526a62;border-radius:8px;padding:5px 10px;margin:6px 0;font-size:11px}
#veil-friends-messenger .vf-composer{display:flex;align-items:center;gap:7px;background:#edf0e9;padding:8px 10px;flex:none}
#veil-friends-messenger .vf-composer-field{display:flex;align-items:center;gap:2px;background:white;border-radius:26px;flex:1;min-width:0;padding:0 5px}
#veil-friends-messenger .vf-composer-field textarea{border:0;background:transparent;padding:13px 10px}
#veil-friends-messenger .vf-round{background:#176c57!important;color:white!important;width:48px!important;height:48px!important;min-width:48px!important}
#veil-friends-messenger .vf-pages{display:flex;justify-content:center;gap:6px;padding:4px;background:#edf0e9;flex:none}
#veil-friends-messenger .vf-pages button{font-size:11px;min-height:28px;padding:5px 8px}
#veil-friends-messenger details:not(.vf-quick-menu){padding:8px 12px;margin:0;border:0;border-radius:0;background:#f7f9f8;color:var(--vf-ink);flex:none}
#veil-friends-messenger details summary{font-size:13px;color:var(--vf-accent);cursor:pointer}
#veil-friends-messenger .vf-quick-menu{position:relative;flex:none;border:0;margin:0;padding:0;background:transparent}
#veil-friends-messenger .vf-quick-menu summary{display:grid;place-items:center;width:40px;height:40px;list-style:none;color:#172b29}
#veil-friends-messenger .vf-quick-menu summary::-webkit-details-marker{display:none}
#veil-friends-messenger .vf-quick-menu[open]{z-index:40}
#veil-friends-messenger .vf-quick-menu[open] button{display:block;margin:4px 0;min-width:130px;text-align:left}
#veil-friends-messenger .vf-update-card{border-bottom:1px solid var(--vf-line);padding:14px 0}
#veil-friends-messenger .vf-update-card p{background:#d9f3e7;border-radius:14px;padding:16px;color:#172b29;white-space:pre-wrap;overflow-wrap:anywhere}
#veil-friends-messenger .vf-call-row{display:flex;gap:12px;align-items:center;width:100%;text-align:left;background:white;border-bottom:1px solid var(--vf-line)}
#veil-friends-messenger .vf-media-tools{flex:none}
#veil-friends-messenger .vf-call-panel[open]{max-height:45vh;overflow:auto}
#veil-friends-messenger .vf-call-panel[style*="position: fixed"]{max-height:none;color:#f7f9f8;background:#101018!important}
`;document.head.append(style);
callPanel.classList.add('vf-call-panel');
function showMessengerView(mode){viewMode=mode;profileGeneration++;updatesGeneration++;listView.hidden=mode!=='list';profileView.hidden=mode!=='profile';statusView.hidden=mode!=='status';callsView.hidden=mode!=='calls';threadView.hidden=mode!=='chat';threadView.style.cssText=mode==='chat'?'display:flex;flex:1;min-height:0;flex-direction:column;overflow:hidden':'display:none';toolbar.hidden=bottomNav.hidden=mode==='chat';viewTitle.textContent=mode==='profile'?'VEIL · You':mode==='status'?'VEIL · Updates':mode==='calls'?'VEIL · Calls':'VEIL';for(const [button,,,v] of tabs){button.classList.toggle('active',mode===v);button.setAttribute('aria-current',mode===v?'page':'false');}if(mode!=='profile'){profileReady=false;previewUrl=setPhoto(myPreview,null,previewUrl);}if(mode!=='chat'){clearPeer();mediaTools.open=false;callPanel.open=false;}quickMenu.open=false;chatMenu.open=false;syncComposer();}
let previousOverflow='',isFull=false;
function resizeMessenger(){if(!panel.open)return;const v=window.visualViewport;panel.style.setProperty('height',(v?.height||window.innerHeight)+'px','important');}
window.visualViewport?.addEventListener('resize',resizeMessenger);
window.addEventListener('resize',resizeMessenger);
function fullMessenger(open){if(open&&!isFull){isFull=true;previousOverflow=document.body.style.overflow;document.body.style.overflow='hidden';showMessengerView('list');resizeMessenger();}else if(!open&&isFull){isFull=false;document.body.style.overflow=previousOverflow;panel.style.removeProperty('height');showMessengerView('list');}}
window.__veilMessengerBack=()=>{if(!panel.open)return false;if(expandedCall){compactCall();return true;}if(viewMode!=='list'){back.click();return true;}panel.open=false;return true;};
showMessengerView('list');
async function heartbeatProfile(){if(session&&panel.open&&!home.hidden&&!document.hidden)try{await profileRequest('heartbeat');}catch{}}
function offlineProfile(){if(session)profileRequest('offline').catch(()=>{});}
setInterval(heartbeatProfile,15000);
document.addEventListener('visibilitychange',()=>{if(document.hidden)offlineProfile();else heartbeatProfile();});
window.addEventListener('pagehide',offlineProfile);

panel.addEventListener('toggle',()=>{fullMessenger(panel.open);if(panel.open){if(localStorage.getItem(keyName)||session)run(async()=>{await refreshInbox();await heartbeatProfile();info.textContent='';});else {renderInbox();info.textContent='';}}else {cancelVoice();window.__veilEndFriendCall?.();offlineProfile();active=null;history.replaceChildren();input.value='';attachment.value='';}});
document.addEventListener('visibilitychange',()=>{if(document.hidden)cancelVoice();});
if(!home.hidden)panel.open=true;
setInterval(()=>{if(!session||document.hidden||busy||voiceDraft)return;run(async()=>{if(panel.open&&!home.hidden){if(active&&viewMode==='chat'){await refreshChat();await refreshPeer();}await refreshInbox();if(viewMode==='calls')renderCallList();}else {const u=await req('unread');notify('unread',{latest:u.latest});}});},10000);
new MutationObserver(()=>{if(home.hidden){cancelVoice();window.__veilEndFriendCall?.();active=null;older=[];lastRows=[];history.replaceChildren();input.value='';attachment.value='';threadView.hidden=true;panel.open=false;}}).observe(home,{attributes:true,attributeFilter:['hidden']});
})();