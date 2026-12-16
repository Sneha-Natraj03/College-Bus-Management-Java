requireRole("student");
let studentMap = null;
let mapLayer = null;

function renderStudentMap(data) {
  const mapElement = document.getElementById("studentMap");
  if (!mapElement || !window.L || !data.collegeLocation) {
    if (mapElement) mapElement.textContent = "Map library could not load. Check your internet connection.";
    return;
  }
  const college = data.collegeLocation;
  if (!studentMap) {
    studentMap = L.map("studentMap").setView([college.lat, college.lng], 14);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
    }).addTo(studentMap);
    mapLayer = L.layerGroup().addTo(studentMap);
  }
  mapLayer.clearLayers();
  const bounds = [[college.lat, college.lng]];
  L.marker([college.lat, college.lng]).bindPopup("<b>" + esc(college.name) + "</b> (College)").addTo(mapLayer);
  (data.mapStops || []).forEach(stop => {
    const selected = stop.name === data.boardingPoint;
    L.circleMarker([stop.lat, stop.lng], {
      radius: selected ? 9 : 6,
      color: selected ? "#d97706" : "#2563eb",
      fillOpacity: 0.85
    }).bindPopup("<b>" + esc(stop.name) + "</b>" + (selected ? "<br>Your selected boarding point" : ""))
      .addTo(mapLayer);
    bounds.push([stop.lat, stop.lng]);
  });
  if (data.boardingPoint) {
    const selectedStop = (data.mapStops || []).find(stop => stop.name === data.boardingPoint);
    if (selectedStop) {
      L.polyline([[selectedStop.lat, selectedStop.lng], [college.lat, college.lng]], {
        color: "#0d9488", weight: 4, dashArray: "7 7"
      }).addTo(mapLayer);
    }
  }
  studentMap.fitBounds(bounds, {padding: [20, 20]});
  setTimeout(() => studentMap.invalidateSize(), 100);
}

async function loadNotifications() {
  const list = document.getElementById("notificationList");
  try {
    const data = await api("/student/notifications");
    const items = data.notifications || [];
    list.innerHTML = items.map(item => `
      <article class="notification ${item.read ? "read" : "unread"}">
        <div><strong>${esc(item.title)}</strong><span class="notification-kind">${esc(item.kind)}</span></div>
        <p>${esc(item.message)}</p><small>${esc(item.createdAt)}</small>
      </article>`).join("") || "<p>No notifications yet. Bus updates will appear here.</p>";
  } catch (e) {
    list.textContent = e.message;
  }
}

async function loadStudent(){
 try{
  const data=await api("/student/dashboard");
  document.getElementById("busNumber").textContent=data.bus?data.bus.busNumber:"Not assigned";
  document.getElementById("routeName").textContent=data.bus?data.bus.route:"Not assigned";
  document.getElementById("currentStop").textContent=data.boardingPoint||"Not selected";
  const select=document.getElementById("boardingPoint");
  select.innerHTML='<option value="">Select your boarding point</option>'+data.boardingPoints.map(p=>`<option value="${esc(p)}">${esc(p)}</option>`).join("");
  select.value=data.boardingPoint||"";
  const boardedBtn=document.getElementById("boardedBtn");
  const boardedMessage=document.getElementById("boardedMessage");
  boardedBtn.disabled=!!data.boardedToday || !data.bus;
  boardedBtn.textContent=data.boardedToday?"Boarding Confirmed Today":"I Have Boarded the Bus";
  if(data.boardedToday) boardedMessage.textContent="Your boarding confirmation has been recorded today.";
  else if(!data.bus) boardedMessage.textContent="A bus must be assigned before you can confirm boarding.";
  const update=data.latestUpdate;
  if(update){
   document.getElementById("busStatus").textContent=update.status==="DELAYED"?"Delayed":"On time";
   document.getElementById("driverName").textContent=update.driverName||"—";
   document.getElementById("updateTime").textContent=update.updatedAt||"—";
   document.getElementById("delayReason").textContent=update.reason||"No delay reported";
   document.getElementById("studentNotice").textContent=update.status==="DELAYED"?"Bus delayed: "+update.reason:"Driver reports that the bus is on time.";
  }else{
   document.getElementById("busStatus").textContent="No update";
  }
  renderStudentMap(data);
 }catch(e){document.getElementById("studentNotice").textContent=e.message;}
}
document.getElementById("boardingForm").addEventListener("submit",async e=>{
 e.preventDefault();const msg=document.getElementById("boardingMessage");
 try{await api("/student/boarding-point",{method:"POST",body:JSON.stringify({boardingPoint:document.getElementById("boardingPoint").value})});msg.textContent="Boarding point saved.";await loadStudent();}
 catch(err){msg.textContent=err.message;}
});
document.getElementById("markReadBtn").addEventListener("click", async () => {
 try { await api("/student/notifications/read", {method:"POST", body:JSON.stringify({})}); await loadNotifications(); }
 catch (e) { document.getElementById("notificationList").textContent=e.message; }
});
loadStudent();
loadNotifications();
setInterval(loadStudent,15000);
setInterval(loadNotifications,15000);

document.getElementById("boardedBtn").addEventListener("click", async () => {
 const button=document.getElementById("boardedBtn");
 const msg=document.getElementById("boardedMessage");
 button.disabled=true;
 try {
  const result=await api("/student/boarded",{method:"POST",body:JSON.stringify({})});
  msg.textContent=result.message;
  await loadStudent();
 } catch(err) {
  msg.textContent=err.message;
  button.disabled=false;
 }
});
