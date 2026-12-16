requireRole("driver");
async function loadDriver(){
 try{
  const data=await api("/driver/dashboard");
  document.getElementById("busNumber").textContent=data.bus?data.bus.busNumber:"Not assigned";
  document.getElementById("routeName").textContent=data.bus?data.bus.route:"Not assigned";
  document.getElementById("driverEmail").textContent=data.email;
 }catch(e){document.getElementById("driverMessage").textContent=e.message;}
}
document.getElementById("statusForm").addEventListener("submit",async e=>{
 e.preventDefault();const status=document.getElementById("statusChoice").value;
 const reason=document.getElementById("delayReason").value.trim();
 const message=document.getElementById("driverMessage");
 try{
  const result=await api("/driver/status",{method:"POST",body:JSON.stringify({status,reason})});
  message.textContent=result.message;
  document.getElementById("lastStatus").textContent=status==="DELAYED"?"Delayed":"On time";
  if(status==="ON_TIME") document.getElementById("delayReason").value="";
 }catch(err){message.textContent=err.message;}
});
loadDriver();

document.getElementById("startJourneyBtn").addEventListener("click", async () => {
 const button=document.getElementById("startJourneyBtn");
 const msg=document.getElementById("journeyMessage");
 if(!confirm("Confirm that the bus has started its journey?")) return;
 button.disabled=true;
 try {
  const result=await api("/driver/start-journey",{method:"POST",body:JSON.stringify({})});
  msg.textContent=result.message;
 } catch(err) {
  msg.textContent=err.message;
  button.disabled=false;
 }
});
