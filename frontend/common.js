const API = "/api";
function token(){ return sessionStorage.getItem("cbtToken") || ""; }
async function api(path, options={}) {
  const headers={"Content-Type":"application/json","Authorization":"Bearer "+token()};
  const response=await fetch(API+path,{...options,headers:{...headers,...(options.headers||{})}});
  const data=await response.json().catch(()=>({error:"Invalid server response"}));
  if(!response.ok) throw new Error(data.error || "Request failed");
  return data;
}
function requireRole(role){
  if(!token()){location.replace("/");return;}
  api("/me").then(user=>{if(user.role!==role) location.replace("/");})
    .catch(()=>{sessionStorage.clear();location.replace("/");});
}
function logout(){sessionStorage.clear();location.href="/";}
function setGreeting(){
  const el=document.getElementById("userName");
  if(el) el.textContent=sessionStorage.getItem("cbtName")||"User";
  const date=document.getElementById("dateTime");
  if(date) date.textContent=new Intl.DateTimeFormat("en-IN",{dateStyle:"medium",timeStyle:"short"}).format(new Date());
}
document.addEventListener("DOMContentLoaded",()=>{
 setGreeting();
 const out=document.getElementById("logoutBtn"); if(out) out.addEventListener("click",logout);
 const menu=document.getElementById("menuBtn"); if(menu) menu.addEventListener("click",()=>document.getElementById("sidebar").classList.toggle("open"));
});
function esc(value){return String(value??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));}
