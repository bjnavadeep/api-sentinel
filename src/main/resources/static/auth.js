"use strict";
const $=id=>document.getElementById(id);
let registering=false;
let registrationConfig={enabled:false,invitationRequired:false};
function setMode(mode) {
 if(mode && !registrationConfig.enabled)return;
 registering=mode;
 $("inviteField").hidden=!mode || !registrationConfig.invitationRequired;
 $("invitationCode").required=mode && registrationConfig.invitationRequired;
 $("invitationCode").value="";
 $("nameField").hidden=!mode; $("confirmationField").hidden=!mode; $("passwordHint").hidden=!mode;
 $("name").required=mode; $("confirmation").required=mode;
 $("password").autocomplete=mode?"new-password":"current-password";
 $("password").minLength=mode?10:0;
 $("authTitle").textContent=mode?"Create your account":"Welcome back";
 $("authSubtitle").textContent=mode?"Set up your personal API monitoring workspace.":"Sign in to access your private monitoring workspace.";
 $("submitAuth").textContent=mode?"Create account":"Sign in";
 $("switchText").textContent=mode?"Already have an account?":"New to API Sentinel?";
 $("switchMode").textContent=mode?"Sign in":"Create an account";
 $("loginTab").classList.toggle("current",!mode);$("registerTab").classList.toggle("current",mode);
 $("loginTab").setAttribute("aria-pressed",String(!mode));$("registerTab").setAttribute("aria-pressed",String(mode));
 $("authError").hidden=true;$("authSuccess").hidden=true;$("password").value="";$("confirmation").value="";
}
$("loginTab").onclick=()=>setMode(false);
$("registerTab").onclick=()=>setMode(true);
$("switchMode").onclick=()=>setMode(!registering);
$("showPassword").onclick=()=>{
 let visible=$("password").type==="text";$("password").type=visible?"password":"text";
 $("showPassword").textContent=visible?"Show":"Hide";$("showPassword").setAttribute("aria-label",visible?"Show password":"Hide password");
};
async function send(path,contentType,body) {
 const tokenRes=await fetch("/api/auth/csrf",{cache:"no-store",credentials:"same-origin"});
 if(!tokenRes.ok)throw new Error("Unable to establish a secure session. Please refresh.");
 const csrf=await tokenRes.json();
 const response=await fetch(path,{method:"POST",credentials:"same-origin",headers:{"Content-Type":contentType,[csrf.headerName]:csrf.token},body});
 if(!response.ok) {
  const data=await response.json().catch(()=>({}));
  throw new Error(data.message || (response.status===403?"Session expired. Please try again.":"Request failed."));
 }
 return response.json();
}
$("authForm").addEventListener("submit",async e=>{
 e.preventDefault();$("authError").hidden=true;$("authSuccess").hidden=true;
 const email=$("email").value.trim().toLowerCase(), password=$("password").value;
 if(registering && password!==$("confirmation").value) {
  $("authError").textContent="Passwords do not match."; $("authError").hidden=false; return;
 }
 $("submitAuth").disabled=true;
 try {
  if(registering) {
   await send("/api/auth/register","application/json",JSON.stringify({name:$("name").value.trim(),email,password,invitationCode:$("invitationCode").value}));
   setMode(false);$("authSuccess").textContent="Account created. Sign in with your new password.";$("authSuccess").hidden=false;$("password").focus();
  } else {
   await send("/login","application/x-www-form-urlencoded",new URLSearchParams({email,password}));
   location.replace("/");
  }
 } catch(err){$("authError").textContent=err.message;$("authError").hidden=false;}
 finally{$("submitAuth").disabled=false;}
});
fetch("/api/auth/me",{cache:"no-store",credentials:"same-origin"}).then(r=>{if(r.ok)location.replace("/");}).catch(()=>{});

$("registerTab").hidden=true;
$("switchMode").parentElement.hidden=true;
fetch("/api/auth/config",{cache:"no-store",credentials:"same-origin"}).then(r=>r.ok?r.json():null).then(config=>{
 if(!config)return;
 registrationConfig=config;
 $("registerTab").hidden=!config.enabled;
 $("switchMode").parentElement.hidden=!config.enabled;
}).catch(()=>{});
