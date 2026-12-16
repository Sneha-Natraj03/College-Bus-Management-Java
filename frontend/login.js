let selectedRole = "student";
let mode = "login"; // login, register, admin
const $ = id => document.getElementById(id);
const stops = [
 "Basavanagudi Police Station", "N R Colony", "Thyagarajanagar",
 "National College Metro Station", "Makkala Koota", "Ramakrishna Ashram",
 "Gandhi Bazar", "North Road", "Lalbagh", "Vidyapeeth"
];
const departments = ["Computer Science and Engineering","Information Science and Engineering",
 "Electronics and Communication Engineering","Electrical and Electronics Engineering",
 "Mechanical Engineering","Civil Engineering","Artificial Intelligence and Machine Learning",
 "Other"];

function field(label, id, type="text", placeholder="", required=true) {
  return `<label for="${id}">${label}</label><input id="${id}" type="${type}" ${required?"required":""} placeholder="${placeholder}" autocomplete="off">`;
}
function selectField(label,id,values,placeholder) {
  return `<label for="${id}">${label}</label><select id="${id}" required><option value="">${placeholder}</option>${values.map(v=>`<option value="${v}">${v}</option>`).join("")}</select>`;
}
function registrationMarkup() {
  if (selectedRole === "student") {
    return field("Full name","name","text","Enter your full name") +
      field("USN","usn","text","Enter your USN") +
      field("Mobile number","mobile","tel","10 digit mobile number") +
      selectField("Department","department",departments,"Select department") +
      selectField("Semester","semester",["1","2","3","4","5","6","7","8"],"Select semester") +
      selectField("Boarding point","boardingPoint",stops,"Select boarding point");
  }
  return field("Driver name","name","text","Enter driver's full name") +
    field("Registration number","registrationNo","text","Enter registration number") +
    field("Mobile number","mobile","tel","10 digit mobile number");
}
function render() {
  const admin = mode === "admin";
  const registering = mode === "register";
  $("formTitle").textContent = admin ? "Administrator login" : registering ? "Create your account" : "Sign in to your account";
  $("formSubtitle").textContent = admin ? "Sign in with the predefined administrator credentials." :
    registering ? `Create a ${selectedRole} account.` : "Sign in as a student or driver.";
  $("userRoleTabs").hidden = admin;
  $("registrationFields").hidden = !registering;
  $("registrationFields").innerHTML = registering ? registrationMarkup() : "";
  $("password").autocomplete = registering ? "new-password" : "current-password";
  $("submitButton").innerHTML = registering ? "Create account <span>→</span>" : "Sign in <span>→</span>";
  $("switchLine").hidden = admin;
  $("adminEntry").hidden = admin;
  $("backEntry").hidden = !admin;
  $("adminHint").hidden = !admin;
  $("formMessage").textContent = "";
  $("formMessage").className = "error";
  document.querySelectorAll(".role-tab").forEach(b => b.classList.toggle("active", b.dataset.role === selectedRole));
}
document.querySelectorAll(".role-tab").forEach(button => button.addEventListener("click", () => {
  selectedRole = button.dataset.role;
  render();
}));
$("switchMode").addEventListener("click", () => {
  mode = mode === "register" ? "login" : "register";
  $("switchPrompt").textContent = mode === "register" ? "Already have an account?" : "New here?";
  $("switchMode").textContent = mode === "register" ? "Sign in" : "Create an account";
  render();
});
$("adminMode").addEventListener("click", () => { mode = "admin"; render(); });
$("backToAccount").addEventListener("click", () => { mode = "login"; render(); });
$("togglePassword").addEventListener("click", () => {
  const input = $("password");
  input.type = input.type === "password" ? "text" : "password";
  $("togglePassword").textContent = input.type === "password" ? "Show" : "Hide";
});
$("accountForm").addEventListener("submit", async event => {
  event.preventDefault();
  const message = $("formMessage");
  const registering = mode === "register";
  const payload = {
    email: $("email").value.trim(),
    password: $("password").value,
    role: mode === "admin" ? "admin" : selectedRole
  };
  if (registering) {
    payload.name = $("name").value.trim();
    if (selectedRole === "student") {
      payload.usn = $("usn").value.trim();
      payload.mobile = $("mobile").value.trim();
      payload.department = $("department").value;
      payload.semester = $("semester").value;
      payload.boardingPoint = $("boardingPoint").value;
    } else {
      payload.registrationNo = $("registrationNo").value.trim();
      payload.mobile = $("mobile").value.trim();
    }
    if (payload.password.length < 6) {
      message.textContent = "Password must contain at least 6 characters.";
      return;
    }
  }
  message.textContent = registering ? "Creating account..." : "Signing in...";
  try {
    const response = await fetch(registering ? "/api/register" : "/api/login", {
      method: "POST", headers: {"Content-Type":"application/json"}, body: JSON.stringify(payload)
    });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || "Request failed");
    if (registering) {
      mode = "login";
      $("switchPrompt").textContent = "New here?";
      $("switchMode").textContent = "Create an account";
      render();
      $("email").value = payload.email;
      message.textContent = "Account created successfully. Please sign in.";
      message.className = "success-message";
      return;
    }
    sessionStorage.setItem("cbtToken", data.token);
    sessionStorage.setItem("cbtRole", data.role);
    sessionStorage.setItem("cbtName", data.name);
    location.href = data.role + ".html";
  } catch (error) {
    message.textContent = error.message;
    message.className = "error";
  }
});
render();
