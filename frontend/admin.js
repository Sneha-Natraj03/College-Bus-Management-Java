
requireRole("admin");
let busCache = [];

// Convert timestamps to Indian Standard Time (IST)

function formatIndianTime(value) {
  if (!value) return "—";

  let timestamp = value;

  // Treat timestamps without a timezone as UTC
  if (
    typeof timestamp === "string" &&
    /^\d{4}-\d{2}-\d{2}T/.test(timestamp) &&
    !/(Z|[+-]\d{2}:?\d{2})$/i.test(timestamp)
  ) {
    timestamp += "Z";
  }

  const date = new Date(timestamp);

  if (Number.isNaN(date.getTime())) {
    return String(value);
  }

  return new Intl.DateTimeFormat("en-IN", {
    timeZone: "Asia/Kolkata",
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: true
  }).format(date);
}


async function loadAdmin() {
  const adminMessage = document.getElementById("adminMessage");
  try {
    const data = await api("/admin/overview");
    busCache = Array.isArray(data.buses) ? data.buses : [];
    const students = Array.isArray(data.students) ? data.students : [];
    const drivers = Array.isArray(data.drivers) ? data.drivers : [];
    const updates = Array.isArray(data.updates) ? data.updates : [];
    const activity = Array.isArray(data.activity) ? data.activity : [];

    document.getElementById("busCount").textContent = busCache.length;
    document.getElementById("studentCount").textContent = data.studentCount ?? 0;
    document.getElementById("driverCount").textContent = data.driverCount ?? 0;
    document.getElementById("updateCount").textContent = updates.length;

    document.getElementById("busRows").innerHTML = busCache.map(b =>
      `<tr><td>${esc(b.busNumber)}</td><td>${esc(b.route)}</td><td>${esc(b.driverName || "Not assigned")}</td><td>${esc(b.driverEmail || "Not assigned")}</td></tr>`
    ).join("") || '<tr><td colspan="4">No buses found.</td></tr>';

    document.getElementById("studentRows").innerHTML = students.map(s =>
      `<tr><td>${esc(s.name || "—")}</td><td>${esc(s.usn || "—")}</td><td>${esc(s.email || "—")}</td><td>${esc(s.mobile || "—")}</td><td>${esc(s.department || "—")}</td><td>${esc(s.semester || "—")}</td><td>${esc(s.boardingPoint || "—")}</td><td>${esc(s.assignedBusNumber || "Not assigned")}</td><td><select class="student-bus-select" data-student="${esc(s.id)}"><option value="">Choose bus</option>${busCache.map(b=>`<option value="${esc(b.id)}" ${b.busNumber===s.assignedBusNumber?"selected":""}>${esc(b.busNumber)} — ${esc(b.route)}</option>`).join("")}</select><button class="small-btn assign-student-btn" data-student="${esc(s.id)}" type="button">Assign</button></td></tr>`
    ).join("") || '<tr><td colspan="9">No students registered.</td></tr>';

    document.getElementById("driverRows").innerHTML = drivers.map(d =>
      `<tr><td>${esc(d.name || "—")}</td><td>${esc(d.registrationNo || "—")}</td><td>${esc(d.email || "—")}</td><td>${esc(d.mobile || "—")}</td><td>${esc(d.assignedBus || "Not assigned")}</td></tr>`
    ).join("") || '<tr><td colspan="5">No drivers registered.</td></tr>';

    document.getElementById("assignBus").innerHTML =
      '<option value="">Select bus</option>' + busCache.map(b =>
        `<option value="${esc(b.id)}">${esc(b.busNumber)}</option>`
      ).join("");

    document.getElementById("updateRows").innerHTML = updates.map(u =>
      `<tr><td>${esc(u.busNumber)}</td><td>${esc(u.route)}</td><td>${esc(u.driverName)}</td><td>${u.status === "DELAYED" ? '<span class="tag danger">Delayed</span>' : u.status === "JOURNEY_STARTED" ? '<span class="tag">Journey started</span>' : '<span class="tag">On time</span>'}</td><td>${esc(u.reason || "—")}</td><td>${esc(formatIndianTime(u.updatedAt))}</td></tr>`
    ).join("") || '<tr><td colspan="6">No driver updates yet.</td></tr>';

    document.getElementById("activityRows").innerHTML = activity.map(a => {
      const isBoarding = a.eventType === "STUDENT_BOARDED";
      return `<tr><td>${isBoarding ? "Student boarded" : "Journey started"}</td><td>${esc(isBoarding ? a.studentName : a.driverName)}</td><td>${esc(a.usn || "—")}</td><td>${esc(a.busNumber)}</td><td>${esc(a.route)}</td><td>${esc(a.boardingPoint || "—")}</td><td>${esc(formatIndianTime(a.createdAt))}</td></tr>`;
    }).join("") || '<tr><td colspan="7">No boarding or journey activity yet.</td></tr>';

    if (adminMessage) adminMessage.textContent = "";
  } catch (e) {
    if (adminMessage) adminMessage.textContent = "Could not load administrator data: " + e.message;
  }
}

document.getElementById("busForm").addEventListener("submit", async e => {
  e.preventDefault();
  const form = e.currentTarget;
  const button = form.querySelector('button[type="submit"]');
  const msg = document.getElementById("busMessage");
  const busNumber = document.getElementById("newBus").value.trim();
  const route = document.getElementById("newRoute").value.trim();

  msg.textContent = "Adding bus...";
  button.disabled = true;
  try {
    const result = await api("/admin/buses", {
      method: "POST",
      body: JSON.stringify({ busNumber, route })
    });
    msg.textContent = result.message || "Bus added successfully.";
    form.reset();
    await loadAdmin();
  } catch (err) {
    msg.textContent = err.message;
  } finally {
    button.disabled = false;
  }
});

document.getElementById("assignForm").addEventListener("submit", async e => {
  e.preventDefault();
  const msg = document.getElementById("assignMessage");
  const id = document.getElementById("assignBus").value;
  try {
    const result = await api("/admin/buses/" + encodeURIComponent(id) + "/assign", {
      method: "POST",
      body: JSON.stringify({
        route: document.getElementById("assignRoute").value.trim(),
        driverEmail: document.getElementById("driverEmailInput").value.trim()
      })
    });
    msg.textContent = result.message || "Bus and route assigned successfully.";
    await loadAdmin();
  } catch (err) {
    msg.textContent = err.message;
  }
});

document.getElementById("studentRows").addEventListener("click", async e => {
  const button = e.target.closest(".assign-student-btn");
  if (!button) return;
  const studentId = button.dataset.student;
  const select = document.querySelector(`.student-bus-select[data-student="${CSS.escape(studentId)}"]`);
  const msg = document.getElementById("adminMessage");
  if (!select || !select.value) { msg.textContent = "Choose a bus for this student first."; return; }
  try {
    const result = await api(`/admin/students/${encodeURIComponent(studentId)}/assign-bus`, {
      method: "POST", body: JSON.stringify({busId: select.value})
    });
    msg.textContent = result.message;
    await loadAdmin();
  } catch (err) { msg.textContent = err.message; }
});

loadAdmin();
setInterval(loadAdmin, 15000);
