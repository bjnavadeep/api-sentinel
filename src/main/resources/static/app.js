"use strict";

const $ = id => document.getElementById(id);
const labels = {UP:"Operational", SLOW:"Slow", DOWN:"Down", PENDING:"Pending", PAUSED:"Paused", RESOLVED:"Recovered", CLOSED:"Closed"};
const colors = {UP:"#64dbaf", SLOW:"#f1bb63", DOWN:"#fa8293", PENDING:"#677a92", PAUSED:"#45556a"};
const state = {data:null, history:[], selected:null, page:"overview", socket:null, refreshTimer:null, refreshing:false, refreshAgain:false, openIds:null, lastSocketEvent:0, targets:[]};

const esc = value => String(value ?? "").replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const fmtTime = value => value ? new Date(value).toLocaleTimeString([], {hour:"2-digit",minute:"2-digit",second:"2-digit"}) : "—";
const fmtDate = value => value ? new Date(value).toLocaleString([], {month:"short",day:"numeric",hour:"2-digit",minute:"2-digit",second:"2-digit"}) : "—";
const fmtMs = value => value == null ? "—" : `${value} ms`;
const fmtPercent = value => value == null ? "—" : `${value.toFixed(1)}%`;
const fmtDuration = (start,end) => {
  const seconds = Math.max(0,Math.floor(((end ? new Date(end) : new Date()) - new Date(start))/1000));
  if (seconds < 60) return `${seconds}s`;
  if (seconds < 3600) return `${Math.floor(seconds/60)}m ${seconds%60}s`;
  return `${Math.floor(seconds/3600)}h ${Math.floor((seconds%3600)/60)}m`;
};
function monitorStatus(m) { return m.active ? m.status : "PAUSED"; }
function badge(status) {
  const valid = Object.hasOwn(labels,status) ? status : "PENDING";
  return `<span class="status ${valid.toLowerCase()}"><i class="status-dot"></i>${labels[valid]}</span>`;
}
function tag(simulated) {
  return simulated ? '<span class="tag demo-tag">DEMO</span>' : '<span class="tag live-tag">LIVE</span>';
}
function empty(columns,text) {
  return `<tr><td colspan="${columns}" class="empty-cell">${esc(text)}</td></tr>`;
}
let csrfToken=null, signingOut=false;
async function request(path, options = {}) {
  const response = await fetch(path, { ...options, credentials:"same-origin", headers: {"Content-Type":"application/json", ...(csrfToken ? {[csrfToken.headerName]:csrfToken.token}:{}), ...(options.headers || {})}, cache:"no-store" });
  if(response.status===401) { signingOut=true; state.socket?.close(); location.replace("/login.html"); throw new Error("Please sign in again"); }
  if (!response.ok) {
    const body = await response.json().catch(()=>({}));
    const error = new Error(body.message || `HTTP ${response.status}`);
    error.status = response.status;
    throw error;
  }
  return response.json();
}

function toast(message, warning = false) {
  const item = document.createElement("div");
  item.className = warning ? "toast warning" : "toast";
  item.textContent = message;
  $("toasts").append(item);
  setTimeout(()=>item.remove(), 5200);
}
function socketStatus(live) {
  $("socketDot").classList.toggle("live",live);
  $("socketLabel").textContent = live ? "Live connection" : "Polling mode";
  $("connectionDetail").textContent = live ? "WebSocket updates connected." : "Automatic refresh every 10 seconds.";
}
function connectSocket() {
  if(signingOut)return;
  const protocol = location.protocol === "https:" ? "wss:" : "ws:";
  const socket = new WebSocket(`${protocol}//${location.host}/ws/updates`);
  state.socket = socket;
  socket.onopen = ()=>{socketStatus(true); scheduleRefresh(0);};
  socket.onmessage = ()=>scheduleRefresh(120);
  socket.onerror = ()=>socket.close();
  socket.onclose = ()=>{socketStatus(false); if(!signingOut)setTimeout(connectSocket,2500);};
}
function scheduleRefresh(delay = 120) {
  clearTimeout(state.refreshTimer);
  state.refreshTimer = setTimeout(refresh,delay);
}
async function refresh() {
  if(signingOut)return;
  if (state.refreshing) { state.refreshAgain = true; return; }
  state.refreshing = true;
  try {
    state.data = await request("/api/dashboard");
    $("errorBanner").hidden = true;
    renderDashboard();
    if (state.selected != null && state.page === "overview") await refreshHistory();
    $("lastUpdated").textContent = "Updated " + fmtTime(new Date());
  } catch (error) {
    $("errorBanner").textContent = "Could not refresh data: " + error.message + ". Retrying automatically.";
    $("errorBanner").hidden = false;
    $("cycleStatus").textContent = "Refresh unavailable";
  } finally {
    state.refreshing = false;
    if (state.refreshAgain) { state.refreshAgain = false; scheduleRefresh(0); }
  }
}

function renderDashboard() {
  const d = state.data;
  const demoCount = d.monitors.filter(m=>m.simulated).length;
  $("modeBanner").hidden = demoCount === 0;
  $("modeText").textContent = `${demoCount} simulated · ${d.total-demoCount} live monitor(s). Dashboard totals include both. Demo measurements are synthetic, not network results.`;
  $("navMonitorCount").textContent = d.total;
  $("navIncidentCount").textContent = d.openIncidents;
  $("metricTotal").textContent = d.total;
  $("metricUptime").textContent = fmtPercent(d.uptime);
  $("metricLatency").textContent = fmtMs(d.avgLatency);
  $("metricIncidents").textContent = d.openIncidents;
  $("monitorBreakdown").textContent = `${d.up} up · ${d.slow} slow · ${d.down} down`;
  $("incidentBreakdown").textContent = `${d.totalChecks} completed checks`;
  $("cycleStatus").textContent = d.running ? "Checking endpoints…" : "Scheduler ready";
  $("runButton").disabled = d.running;
  $("runButton").innerHTML = d.running ? "Checking…" : '<span aria-hidden="true">↻</span> Run checks';
  $("intervalText").textContent = `Every ${d.intervalMs/1000}s · slow ≥ ${d.slowMs} ms`;
  $("healthTotal").textContent = d.total;
  let offset=0;
  const health = [["UP",d.up],["SLOW",d.slow],["DOWN",d.down],["PENDING",d.pending],["PAUSED",d.paused]];
  const ring = health.filter(([,count])=>count>0).map(([status,count])=>{
    const start = offset;
    offset += d.total === 0 ? 0 : count/d.total*100;
    return `${colors[status]} ${start}% ${offset}%`;
  });
  $("healthDonut").style.background = ring.length ? `conic-gradient(${ring.join(",")})` : colors.PENDING;
  $("healthLegend").innerHTML = health.map(([status,count])=>`<div class="health-row"><i class="status-dot" style="color:${colors[status]}"></i>${labels[status]}<strong>${count}</strong></div>`).join("");

  const selector = $("chartMonitor");
  if (!d.monitors.some(m=>m.id===state.selected)) {
    state.selected = d.monitors[0]?.id ?? null;
    state.history = [];
  }
  const options = d.monitors.map(m=>`<option value="${Number(m.id)}">${esc(m.name)}${m.simulated?" (demo)":""}</option>`).join("");
  if (selector.dataset.options !== options) {
    selector.innerHTML = options || '<option value="">No monitors</option>';
    selector.dataset.options = options;
  }
  selector.value = state.selected ?? "";
  renderMonitorRows();
  renderChecks();
  renderIncidents();

  const open = new Set(d.incidents.filter(i=>!i.resolvedAt).map(i=>i.id));
  if (state.openIds) {
    d.incidents.filter(i=>open.has(i.id)&&!state.openIds.has(i.id)).forEach(i=>toast(`${i.simulated?"Demo outage":"Outage"} detected: ${i.monitorName}`,true));
    d.incidents.filter(i=>i.resolvedAt&&state.openIds.has(i.id)).forEach(i=>toast(`${i.monitorName}: ${i.resolution || "incident ended"}`));
  }
  state.openIds = open;
}
function renderMonitorRows() {
  if (!state.data) return;
  const query = $("monitorSearch").value.trim().toLowerCase();
  const status = $("statusFilter").value;
  const filtered = state.data.monitors.filter(m=>
    (status==="ALL"||monitorStatus(m)===status) && (m.name.toLowerCase().includes(query)||m.target.toLowerCase().includes(query)));
  $("monitorCountText").textContent = `Showing ${filtered.length} of ${state.data.total} monitors · lifetime check-based uptime`;
  $("monitorRows").innerHTML = filtered.map(m=>`<tr>
    <td><button class="endpoint-name" data-chart="${Number(m.id)}">${esc(m.name)}</button><div class="endpoint-meta">${tag(m.simulated)}<span class="endpoint-target" title="${esc(m.target)}">${esc(m.target)}</span></div></td>
    <td>${badge(monitorStatus(m))}</td>
    <td>${fmtMs(m.latencyMs)}</td>
    <td>${fmtPercent(m.uptime)}</td>
    <td>${m.httpCode ?? "—"} / ${m.attempts || "—"}</td>
    <td>${fmtTime(m.lastChecked)}</td>
    <td><button class="action-button" data-active="${Number(m.id)}" data-value="${!m.active}">${m.active?"Pause":"Resume"}</button></td>
  </tr>`).join("") || empty(7,"No monitors match the current filter.");
}
function renderChecks() {
  const d = state.data;
  const names = new Map(d.monitors.map(m=>[m.id,m]));
  $("checkRows").innerHTML = d.recentChecks.map(c=>{
    const m = names.get(c.monitorId);
    return `<tr><td>${fmtTime(c.checkedAt)}</td><td>${esc(m?.name || "Monitor "+c.monitorId)} ${m?tag(m.simulated):""}</td><td>${badge(c.status)}</td><td>${fmtMs(c.latencyMs)}</td><td>${c.attempts}</td><td class="reason">${esc(c.message)}</td></tr>`;
  }).join("") || empty(6,"No checks completed yet. Run a monitoring cycle to get started.");
}
function renderIncidents() {
  if (!state.data) return;
  const items = state.data.incidents.filter(i=>!$("openOnly").checked||!i.resolvedAt);
  $("incidentRows").innerHTML = items.map(i=>{
    const status = !i.resolvedAt ? "DOWN" : i.resolution === "Service recovered" ? "RESOLVED":"CLOSED";
    return `<tr><td>${esc(i.monitorName)} ${tag(i.simulated)}</td><td>${badge(status)}</td><td>${fmtDate(i.startedAt)}</td><td>${fmtDate(i.resolvedAt)}</td><td>${fmtDuration(i.startedAt,i.resolvedAt)}</td><td class="reason">${esc(i.reason)}${i.resolution?`<small>${esc(i.resolution)}</small>`:""}</td></tr>`;
  }).join("") || empty(6,"No matching incidents. Try the outage-and-recovery demo.");
}
async function refreshHistory() {
  const id = state.selected;
  if (id == null) { state.history=[]; drawChart(); return; }
  const results = await request(`/api/monitors/${id}/history`);
  if (id !== state.selected) return;
  state.history = results.slice().reverse();
  drawChart();
}
function drawChart() {
  const canvas = $("latencyChart");
  const selectedMonitor = state.data?.monitors.find(m=>m.id===state.selected);
  const history = state.history;
  const last = history.at(-1);
  $("chartCurrent").textContent = last ? fmtMs(last.latencyMs) : "—";
  $("chartLabel").textContent = selectedMonitor ? `${selectedMonitor.simulated?"Simulated":"Live"} · ${last?labels[last.status]:"Waiting for check"}` : "Choose an endpoint";
  canvas.setAttribute("aria-label", selectedMonitor
    ? `Response history for ${selectedMonitor.name}: ${history.length} checks, last ${last?labels[last.status]+", "+fmtMs(last.latencyMs):"not available"}`
    : "No endpoint selected");
  $("chartEmpty").hidden = history.length>0;
  if (!history.length || canvas.clientWidth===0) return;
  const w=canvas.clientWidth,h=canvas.clientHeight, dpr=window.devicePixelRatio||1;
  canvas.width = Math.round(w*dpr); canvas.height = Math.round(h*dpr);
  const ctx=canvas.getContext("2d"); ctx.scale(dpr,dpr);
  const pad={l:47,r:12,t:12,b:27}, pw=w-pad.l-pad.r, ph=h-pad.t-pad.b;
  if (pw<10||ph<10) return;
  const slow=state.data?.slowMs || 1000;
  const values=history.filter(c=>c.status!=="DOWN"&&c.latencyMs!=null).map(c=>c.latencyMs);
  const max=Math.max(100,slow,...values);
  const step=Math.max(50,Math.ceil(max/4/50)*50), yMax=step*4;
  const x=i=>pad.l+(history.length===1?pw/2:i/(history.length-1)*pw);
  const y=v=>pad.t+ph-(v/yMax)*ph;
  ctx.font="10px Segoe UI, sans-serif"; ctx.fillStyle="#90a2b7"; ctx.textAlign="right"; ctx.textBaseline="middle";
  for (let i=0;i<=4;i++) {
    ctx.strokeStyle="#243345";ctx.beginPath();ctx.moveTo(pad.l,y(i*step));ctx.lineTo(w-pad.r,y(i*step));ctx.stroke();
    ctx.fillText(String(i*step),pad.l-8,y(i*step));
  }
  ctx.save();ctx.strokeStyle="#f1bb63";ctx.setLineDash([5,5]);ctx.beginPath();ctx.moveTo(pad.l,y(slow));ctx.lineTo(w-pad.r,y(slow));ctx.stroke();ctx.restore();
  ctx.strokeStyle="#6ce5bd";ctx.lineWidth=2;ctx.beginPath();
  let previous=false;
  history.forEach((point,i)=>{
    if(point.status==="DOWN"||point.latencyMs==null){previous=false;return;}
    if(previous)ctx.lineTo(x(i),y(point.latencyMs));else ctx.moveTo(x(i),y(point.latencyMs));
    previous=true;
  });
  ctx.stroke();
  history.forEach((point,i)=>{
    const failed=point.status==="DOWN";
    if(!failed&&point.latencyMs==null)return;
    ctx.fillStyle=failed?"#fa8293":point.status==="SLOW"?"#f1bb63":"#6ce5bd";
    ctx.beginPath();ctx.arc(x(i),failed?y(0):y(point.latencyMs),failed?4:3,0,Math.PI*2);ctx.fill();
  });
  ctx.fillStyle="#90a2b7";ctx.textBaseline="top";ctx.textAlign="center";
  const ticks = Math.min(history.length,pw<300?3:5);
  const indices = new Set(Array.from({length:ticks},(_,i)=>ticks===1?0:Math.round(i*(history.length-1)/(ticks-1))));
  indices.forEach(i=>{const label=fmtTime(history[i].checkedAt);ctx.fillText(label,Math.max(29,Math.min(w-28,x(i))),h-17);});
}
function setPage(page) {
  const meta={overview:["Overview","Service overview","Monitor endpoint availability, latency and incidents in real time."],monitors:["Monitors","Endpoint monitors","Inspect check results and manage monitoring schedules."],incidents:["Incidents","Incident history","Investigate outages and observed recovery times."]};
  if (!meta[page]) page="overview";
  state.page=page;
  $("breadcrumb").textContent=meta[page][0];
  $("pageTitle").textContent=meta[page][1];
  $("pageDescription").textContent=meta[page][2];
  $("overviewPage").hidden=page!=="overview";
  $("monitorPage").hidden=page==="incidents";
  $("incidentsPage").hidden=page==="monitors";
  document.querySelectorAll("[data-page]").forEach(button=>{
    button.classList.toggle("selected",button.dataset.page===page);
    if(button.dataset.page===page)button.setAttribute("aria-current","page");else button.removeAttribute("aria-current");
  });
  if(page==="overview")scheduleRefresh(0);
  window.scrollTo({top:0,behavior:"instant"});
}
document.querySelectorAll("[data-page]").forEach(button=>button.addEventListener("click",()=>{location.hash=button.dataset.page;}));
window.addEventListener("hashchange",()=>setPage(location.hash.slice(1)));
$("monitorSearch").addEventListener("input",renderMonitorRows);
$("statusFilter").addEventListener("change",renderMonitorRows);
$("openOnly").addEventListener("change",renderIncidents);
$("chartMonitor").addEventListener("change",()=>{
  state.selected=Number($("chartMonitor").value);state.history=[];drawChart();
  refreshHistory().catch(e=>toast(e.message,true));
});
$("monitorRows").addEventListener("click",async event=>{
  const button=event.target.closest("button");
  if (!button) return;
  if(button.dataset.chart){
    state.selected=Number(button.dataset.chart);state.history=[];
    if(state.page!=="overview")location.hash="overview";
    else {renderDashboard();drawChart();refreshHistory().catch(e=>toast(e.message,true));}
    return;
  }
  if(button.dataset.active){
    button.disabled=true;
    try {
      const active=button.dataset.value==="true";
      await request(`/api/monitors/${Number(button.dataset.active)}/active`,{method:"PATCH",body:JSON.stringify({active})});
      toast(active?"Monitor resumed; awaiting next check.":"Monitor paused.");
      scheduleRefresh(0);
    } catch(e){toast(e.message,true);button.disabled=false;}
  }
});
$("runButton").addEventListener("click",async()=>{
  $("runButton").disabled=true;
  try {
    const result=await request("/api/checks/run",{method:"POST"});
    toast(result.message);
  } catch(e){toast(e.message,e.status!==409);}
  finally{scheduleRefresh(0);}
});
const dialog=$("addDialog");
$("addButton").addEventListener("click",async()=>{
  $("addForm").reset();$("formError").hidden=true;
  dialog.showModal();
  $("targetSelect").innerHTML='<option value="">Loading targets…</option>';
  $("saveMonitor").disabled=true;
  try{
    state.targets=await request("/api/targets");
    $("targetSelect").innerHTML='<option value="">Select a target</option>'+state.targets.map(t=>`<option value="${esc(t.target)}">${esc(t.label)}</option>`).join("");
    $("saveMonitor").disabled=false;
  }catch(e){$("formError").hidden=false;$("formError").textContent=e.message;}
});
$("closeDialog").addEventListener("click",()=>dialog.close());
$("cancelDialog").addEventListener("click",()=>dialog.close());
$("addForm").addEventListener("submit",async event=>{
  event.preventDefault();
  $("saveMonitor").disabled=true;$("formError").hidden=true;
  try{
    const result=await request("/api/monitors",{method:"POST",body:JSON.stringify({name:$("monitorName").value.trim(),target:$("targetSelect").value})});
    toast(`${result.name} added. Run checks to begin monitoring.`);
    dialog.close();scheduleRefresh(0);
  }catch(e){$("formError").hidden=false;$("formError").textContent=e.message;}
  finally{$("saveMonitor").disabled=false;}
});
new ResizeObserver(drawChart).observe($("latencyChart"));
setPage(location.hash.slice(1));
socketStatus(false);
$("logoutButton").addEventListener("click", async()=>{
  signingOut=true;$("logoutButton").disabled=true;
  try { await request("/logout",{method:"POST"}); state.socket?.close(); location.replace("/login.html"); }
  catch(e){ signingOut=false; $("logoutButton").disabled=false; toast(e.message,true); }
});
(async()=>{
  try {
    const profile=await request("/api/auth/me");
    csrfToken=await request("/api/auth/csrf");
    $("accountName").textContent=profile.name;
    $("accountName").title=profile.email;
    $("accountAvatar").textContent=profile.name.charAt(0).toUpperCase();
    connectSocket();refresh();setInterval(refresh,10000);
  } catch(e) { if(!signingOut){$("errorBanner").textContent=e.message;$("errorBanner").hidden=false;} }
})();
