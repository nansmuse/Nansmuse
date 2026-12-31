(function(){
if(window.__apsBlobDownload===4)return;
window.__apsBlobDownload=4;
var blobs=window.__apsBlobs||new Map();window.__apsBlobs=blobs;
var lastKey='',lastAt=0;
if(!window.__apsCreatePatched){
  window.__apsCreatePatched=1;
  var origCreate=URL.createObjectURL.bind(URL);
  URL.createObjectURL=function(o){var u=origCreate(o);try{if(o instanceof Blob)blobs.set(u,o);}catch(e){}return u;};var origRevoke=URL.revokeObjectURL.bind(URL);URL.revokeObjectURL=function(u){try{blobs.delete(u);}catch(e){}return origRevoke(u);};
}

// Tangkap respons video dari fetch/XHR halaman sendiri (header aslinya ikut).
if(!window.__apsFetchPatched){
  window.__apsFetchPatched=1;
  var origFetch=window.fetch;
  if(origFetch){
    window.fetch=function(){
      var p=origFetch.apply(this,arguments);
      try{
        p.then(function(r){
          try{
            var ct=(r.headers&&r.headers.get('content-type'))||'';
            if(r.ok&&(ct.indexOf('video/')===0)){
              r.clone().blob().then(function(b){
                if(b&&b.size>20000&&r.status===200){try{blobs.set(URL.createObjectURL(b),b);}catch(e){}}
              }).catch(function(){});
            }
          }catch(e){}
        }).catch(function(){});
      }catch(e){}
      return p;
    };
  }
}
window.__apsReloadVideoForCapture=function(){
  try{
    var vids=all('video').filter(function(v){return visible(v);});
    vids.sort(function(a,b){return rectOf(b).width*rectOf(b).height-rectOf(a).width*rectOf(a).height;});
    var v=vids[0];
    if(!v){progress('⏳ Video belum tampil. Ketuk satu hasil video sampai tampil besar.');return false;}
    v.muted=true;
    var src=v.currentSrc||v.src||'';
    progress('⏳ Memuat ulang video agar alirannya tertangkap aplikasi…');
    try{v.pause();}catch(e){}
    try{v.currentTime=0;}catch(e){}
    try{v.load();}catch(e){}
    var steps=[0,0.25,0.5,0.75,0.95],i=0;
    var timer=setInterval(function(){
      try{
        if(v.duration&&isFinite(v.duration)&&i<steps.length){
          v.currentTime=Math.min(v.duration-0.1,v.duration*steps[i]);
        }
        v.muted=true;
        var pr=v.play();if(pr&&pr.catch)pr.catch(function(){});
      }catch(e){}
      i++;
      if(i>steps.length+4)clearInterval(timer);
    },1600);
    return true;
  }catch(e){return false;}
};

function progress(m){try{AndroidExecDownload.reportProgress(m);}catch(e){}}
function fail(m){try{AndroidExecDownload.reportError(m);}catch(e){}}
function ext(t){return t&&t.indexOf('video/')===0?'.mp4':t&&t.indexOf('png')>=0?'.png':t&&t.indexOf('jpeg')>=0?'.jpg':t&&t.indexOf('webp')>=0?'.webp':'';}
function stamp(){var d=new Date(),p=function(n){return String(n).padStart(2,'0');};return d.getFullYear()+p(d.getMonth()+1)+p(d.getDate())+'-'+p(d.getHours())+p(d.getMinutes())+p(d.getSeconds());}
async function validVideo(blob){
  if(!blob||blob.size<20000)return false;
  if(blob.type&&blob.type.indexOf('text/')===0)return false;
  if(blob.type&&blob.type.indexOf('application/json')===0)return false;
  try{
    var h=new Uint8Array(await blob.slice(0,16).arrayBuffer());
    var s=String.fromCharCode.apply(null,h);
    if(s.indexOf('ftyp')>=0)return true;
    if(h[0]===0x1a&&h[1]===0x45&&h[2]===0xdf&&h[3]===0xa3)return true;
    return !!(blob.type&&blob.type.indexOf('video/')===0);
  }catch(e){return !!(blob.type&&blob.type.indexOf('video/')===0);}
}
async function saveBlob(blob,name,expectVideo){
  if(!blob||!blob.size)return false;
  if(expectVideo&&!(await validVideo(blob)))return false;
  var key=name+'|'+blob.size+'|'+blob.type,now=Date.now();
  if(key===lastKey&&now-lastAt<3000)return true;
  if(!name)name=(blob.type&&blob.type.indexOf('video/')===0?'Hasil-Video-Flow-'+stamp():'Hasil-Download-'+stamp())+ext(blob.type);
  if(!window.AndroidExecDownload||!AndroidExecDownload.begin(name,blob.type||'video/mp4',blob.size))return false;
  try{
    var step=196608;
    for(var i=0;i<blob.size;i+=step){
      var part=new Uint8Array(await blob.slice(i,Math.min(i+step,blob.size)).arrayBuffer()),bin='';
      for(var j=0;j<part.length;j+=32768)bin+=String.fromCharCode.apply(null,part.subarray(j,Math.min(j+32768,part.length)));
      if(!AndroidExecDownload.chunk(btoa(bin)))throw new Error('chunk');
    }
    AndroidExecDownload.finish();lastKey=key;lastAt=Date.now();return true;
  }catch(e){try{AndroidExecDownload.fail();}catch(x){}return false;}
}
function roots(){
  var out=[],seen=new Set(),queue=[document];
  while(queue.length&&out.length<40){
    var r=queue.shift();if(!r||seen.has(r))continue;seen.add(r);out.push(r);
    try{
      r.querySelectorAll('*').forEach(function(el){
        if(el.shadowRoot)queue.push(el.shadowRoot);
        if(el.tagName==='IFRAME'){try{if(el.contentDocument)queue.push(el.contentDocument);}catch(e){}}
      });
    }catch(e){}
  }
  return out;
}
function all(sel){var out=[];roots().forEach(function(r){try{out=out.concat([].slice.call(r.querySelectorAll(sel)));}catch(e){}});return out;}
function rectOf(el){try{return el.getBoundingClientRect();}catch(e){return{top:99999,left:99999,width:0,height:0,bottom:0,right:0};}}
function visible(el){var r=rectOf(el);return r.width>40&&r.height>40&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth;}
function candidates(){
  var map=new Map();
  function add(url,el,bonus){
    if(!url||typeof url!=='string')return;
    url=url.trim();
    if(!(url.indexOf('blob:')===0||url.indexOf('https://')===0||url.indexOf('data:video')===0))return;
    if(/\.(jpg|jpeg|png|webp|gif|svg)(\?|#|$)/i.test(url))return;
    var r=el?rectOf(el):{top:9999,left:9999,width:0,height:0};
    var area=Math.max(0,r.width)*Math.max(0,r.height);
    var playing=!!(el&&el.tagName==='VIDEO'&&!el.paused&&!el.ended&&el.readyState>0);
    var score=(bonus||0)+(playing?100000000:0)+(el&&visible(el)?10000000:0)+Math.min(area,2000000);
    var old=map.get(url);
    if(!old||score>old.score)map.set(url,{url:url,score:score,top:r.top,left:r.left,area:area,playing:playing});
  }
  all('video').forEach(function(v){
    add(v.currentSrc,v,5000);add(v.src,v,4900);
    try{v.querySelectorAll('source').forEach(function(s){add(s.src,v,4800);});}catch(e){}
    ['data-src','data-video-src','data-video-url','data-url'].forEach(function(a){add(v.getAttribute&&v.getAttribute(a),v,3000);});
  });
  all('a[download],a[href*=".mp4"],a[href*=".webm"],[data-video-url],[data-video-src]').forEach(function(el){
    add(el.href,el,2000);
    ['data-video-url','data-video-src','data-src','data-url'].forEach(function(a){add(el.getAttribute&&el.getAttribute(a),el,1800);});
  });
  blobs.forEach(function(b,u){if(b&&b.type&&b.type.indexOf('video/')===0)add(u,null,1500);});
  try{
    var res=performance.getEntriesByType('resource').slice().reverse();
    res.forEach(function(e,i){
      if(/\.(mp4|webm|mov)(\?|#|$)/i.test(e.name)||e.initiatorType==='video')add(e.name,null,1000-i);
    });
  }catch(e){}
  var list=[].slice.call(map.values());
  var vw=Math.max(innerWidth,1),vh=Math.max(innerHeight,1);
  list.sort(function(a,b){
    if(a.playing!==b.playing)return a.playing?-1:1;
    var aLarge=a.area>vw*vh*0.16,bLarge=b.area>vw*vh*0.16;
    if(aLarge||bLarge)return b.score-a.score;
    if(a.area>0&&b.area>0){
      if(Math.abs(a.top-b.top)>24)return a.top-b.top;
      return a.left-b.left;
    }
    return b.score-a.score;
  });
  return list;
}
async function fetchBlob(url){
  var b=blobs.get(url);if(b)return b;
  var r=await fetch(url,{credentials:'include'});
  if(!r.ok)throw new Error('http '+r.status);
  var ct=(r.headers.get('content-type')||'').toLowerCase();
  if(ct.indexOf('text/html')===0||ct.indexOf('application/json')===0)throw new Error('bukan video');
  return await r.blob();
}
async function tryCandidates(){
  var list=candidates();
  for(var i=0;i<list.length;i++){
    try{
      progress('⏳ Video ditemukan. Mengambil file video '+(i+1)+' dari '+list.length+'…');
      if(list[i].url.indexOf('https://')===0&&window.AndroidExecDownload&&AndroidExecDownload.saveUrl){
        if(AndroidExecDownload.saveUrl(list[i].url))return true;
        // cadangan: fetch dari konteks halaman (cookie sesi ikut)
        try{
          var fb=await fetchBlob(list[i].url);
          if(await saveBlob(fb,'Hasil-Video-Flow-'+stamp()+'.mp4',true))return true;
        }catch(e2){}
        continue;
      }
      var b=await fetchBlob(list[i].url);
      if(await saveBlob(b,'Hasil-Video-Flow-'+stamp()+'.mp4',true))return true;
    }catch(e){}
  }
  return false;
}
function openNewestCard(){
  var media=all('video,img,canvas').filter(function(el){
    var r=rectOf(el);return visible(el)&&r.width>90&&r.height>90&&r.top>-40;
  });
  media.sort(function(a,b){
    var ra=rectOf(a),rb=rectOf(b);
    if(Math.abs(ra.top-rb.top)>24)return ra.top-rb.top;
    return ra.left-rb.left;
  });
  for(var i=0;i<media.length;i++){
    var el=media[i],target=el;
    for(var n=0;n<7&&target;n++){
      var tag=(target.tagName||'').toUpperCase();
      var role=target.getAttribute&&target.getAttribute('role');
      var cur='';try{cur=getComputedStyle(target).cursor;}catch(e){}
      if(tag==='A'||tag==='BUTTON'||role==='button'||target.tabIndex>=0||cur==='pointer')break;
      target=target.parentElement;
    }
    target=target||el;
    try{
      target.scrollIntoView({block:'center'});
      ['pointerdown','mousedown','pointerup','mouseup','click'].forEach(function(type){
        target.dispatchEvent(new MouseEvent(type,{bubbles:true,cancelable:true,view:window}));
      });
      if(target.click)target.click();
      return true;
    }catch(e){}
  }
  return false;
}
function sleep(ms){return new Promise(function(r){setTimeout(r,ms);});}
window.__apsSaveCurrentVideo=async function(){
  if(window.__apsSaving){progress('⏳ Penyimpanan video masih berjalan. Tunggu sampai selesai.');return;}
  window.__apsSaving=1;
  try{
    var diag=candidates();progress('⏳ Mencari video Flow… terdeteksi '+diag.length+' kandidat'+(diag.length?(' ('+diag.slice(0,4).map(function(c){return c.url.split(':')[0]+(c.playing?'/berputar':'');}).join(', ')+')'):'')+'.');
    if(await tryCandidates())return;
    progress('⏳ Membuka hasil video terbaru, lalu mengambil videonya…');
    var opened=openNewestCard();
    for(var i=0;i<14;i++){
      await sleep(800);
      all('video').forEach(function(v){try{v.muted=true;if(v.paused)v.play().catch(function(){});}catch(e){}});
      if(await tryCandidates())return;
      if(i===5&&opened)openNewestCard();
    }
    fail('Video belum berhasil diambil. Ketuk satu video sampai tampil besar dan berputar, lalu tekan Simpan Video lagi. Bila tetap gagal: pakai menu Download resmi Flow, atau tombol Browser lalu Simpan Video Manual di Eksekusi. Tidak perlu generate ulang.');
  }catch(e){
    fail('Video Flow gagal diambil. Ketuk satu video sampai berputar, lalu tekan Simpan Video lagi. Bila tetap gagal: menu Download resmi Flow, atau Browser lalu Simpan Video Manual. Tidak perlu generate ulang.');
  }finally{window.__apsSaving=0;}
};
window.__apsSaveBlobUrl=async function(url,name){
  try{
    var b=await fetchBlob(url);
    var isVideo=!!(b.type&&b.type.indexOf('video/')===0)||/\.(mp4|webm|mov)$/i.test(name||'');
    if(!(await saveBlob(b,name||'',isVideo)))fail('Download Flow belum berhasil disimpan. Tekan Simpan Video di atas, atau pakai menu Download resmi Flow.');
  }catch(e){fail('Download Flow gagal diambil. Tekan Simpan Video di atas, atau pakai Browser lalu Simpan Video Manual.');}
};
function isDownload(a){return a&&a.href&&(a.href.indexOf('blob:')===0||a.href.indexOf('data:')===0)&&(a.hasAttribute('download')||a.download);}
function handle(a){window.__apsSaveBlobUrl(a.href,a.download||'');}
document.addEventListener('click',function(e){var path=e.composedPath?e.composedPath():[e.target];var a=null;for(var i=0;i<path.length;i++){if(path[i]&&path[i].tagName==='A'){a=path[i];break;}}if(isDownload(a)){e.preventDefault();e.stopImmediatePropagation();handle(a);}},true);
if(!window.__apsAnchorPatched){
  window.__apsAnchorPatched=1;
  var origClick=HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click=function(){if(isDownload(this)){handle(this);return;}return origClick.apply(this,arguments);};
}
})();
