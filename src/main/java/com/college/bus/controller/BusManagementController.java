package com.college.bus.controller;

import com.college.bus.CollegeBusApplication;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * REST API for the college bus system. This controller intentionally preserves the URL paths
 * and JSON field names expected by the supplied HTML/JavaScript frontend.
 * OOP: this is a class; Spring creates its object (bean) and injects MongoTemplate into it.
 */
@RestController
public class BusManagementController implements WebMvcConfigurer {
    private final MongoTemplate mongo;
    private final Map<String, String> sessions = new ConcurrentHashMap<>(); // token -> email
    private final Path frontend = Paths.get("frontend").toAbsolutePath().normalize();

    public BusManagementController(MongoTemplate mongo) { this.mongo = mongo; }

    private static final List<String> STOPS = List.of("Basavanagudi Police Station", "N R Colony", "Thyagarajanagar",
        "National College Metro Station", "Makkala Koota", "Ramakrishna Ashram", "Gandhi Bazar", "North Road", "Lalbagh", "Vidyapeeth");
    private static final Map<String,Object> COLLEGE = Map.of("name", "BMS College of Engineering", "lat", 12.9416, "lng", 77.5650);
    private static final List<Map<String,Object>> MAP_STOPS = List.of(
        stop("Basavanagudi Police Station",12.9428,77.5680), stop("N R Colony",12.9367,77.5684),
        stop("Thyagarajanagar",12.9340,77.5700), stop("National College Metro Station",12.9502,77.5680),
        stop("Makkala Koota",12.9458,77.5686), stop("Ramakrishna Ashram",12.9445,77.5680),
        stop("Gandhi Bazar",12.9438,77.5688), stop("North Road",12.9400,77.5660),
        stop("Lalbagh",12.9507,77.5848), stop("Vidyapeeth",12.9375,77.5680));
    private static Map<String,Object> stop(String name,double lat,double lng) { return Map.of("name",name,"lat",lat,"lng",lng); }

    // Serve the existing frontend files without changing their paths.
    @Override public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**").addResourceLocations(frontend.toUri().toString());
    }
    @GetMapping(value="/", produces=MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> home() throws Exception {
        Path index = frontend.resolve("index.html");
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(new UrlResource(index.toUri()));
    }

    private Document find(String collection, Criteria criteria) { return mongo.findOne(Query.query(criteria), Document.class, collection); }
    private List<Document> all(String collection, Criteria criteria, String sortField, Sort.Direction direction, int limit) {
        Query q = Query.query(criteria).with(Sort.by(direction, sortField)); if (limit > 0) q.limit(limit);
        return mongo.find(q, Document.class, collection);
    }
    private static String s(Object value) { return value == null ? "" : String.valueOf(value).trim(); }
    private static Map<String,Object> error(String message) { return Map.of("error", message); }
    private static Map<String,Object> message(String value) { return Map.of("message", value); }
    private ResponseEntity<Map<String,Object>> bad(String msg, HttpStatus status) { return ResponseEntity.status(status).body(error(msg)); }
    private Map<String,Object> publicUser(Document user) {
        Map<String,Object> out = new LinkedHashMap<>();
        for (String key : List.of("name","email","role","boardingPoint","usn","mobile","department","semester","registrationNo")) out.put(key,user.get(key));
        return out;
    }
    private Map<String,Object> busView(Document bus) {
        if (bus == null) return null;
        Map<String,Object> out = new LinkedHashMap<>(); out.put("id", id(bus)); out.put("busNumber",bus.getOrDefault("busNumber",""));
        out.put("route",bus.getOrDefault("route","")); out.put("driverEmail",bus.getOrDefault("assignedDriverEmail","")); return out;
    }
    private String id(Document d) { Object id=d.get("_id"); return id == null ? "" : id.toString(); }
    private Map<String,Object> updateView(Document d) {
        if (d == null) return null;
        Map<String,Object> out=new LinkedHashMap<>();
        for(String k:List.of("busNumber","route","driverName","status","reason")) out.put(k,d.getOrDefault(k,""));
        Object when=d.get("updatedAt"); out.put("updatedAt", when == null ? "" : when.toString()); return out;
    }
    private Document currentUser(HttpServletRequest request) {
        String auth=request.getHeader("Authorization");
        if(auth==null || !auth.startsWith("Bearer ")) return null;
        String email=sessions.get(auth.substring(7)); if(email==null) return null;
        return find("users",Criteria.where("email").is(email));
    }
    private ResponseEntity<Map<String,Object>> authError(Document user,String role) {
        if(user==null) return bad("Please sign in again.",HttpStatus.UNAUTHORIZED);
        if(role!=null && !role.equals(user.getString("role"))) return bad("You do not have permission for this page.",HttpStatus.FORBIDDEN);
        return null;
    }
    private void createNotification(Document student,String title,String msg,String kind) {
        mongo.insert(new Document("studentEmail",student.getString("email")).append("title",title).append("message",msg)
            .append("kind",kind).append("createdAt",new Date()).append("read",false),"notifications");
    }
    private void notifyBusStudents(String busNo,String title,String msg,String kind) {
        for(Document student:mongo.find(Query.query(Criteria.where("role").is("student").and("assignedBusNumber").is(busNo)),Document.class,"users"))
            createNotification(student,title,msg,kind);
    }
    private boolean validObjectId(String id) { return ObjectId.isValid(id); }
    private Date date(Object value) { return value instanceof Date ? (Date)value : new Date(); }
    private String today() { return LocalDate.now(ZoneOffset.UTC).toString(); }

    @PostMapping("/api/register")
    public ResponseEntity<Map<String,Object>> register(@RequestBody(required=false) Map<String,Object> body) throws Exception {
        if(body==null) body=Map.of();
        String name=s(body.get("name")), email=s(body.get("email")).toLowerCase(), password=s(body.get("password")), role=s(body.get("role")).toLowerCase();
        String adminEmail=System.getenv().getOrDefault("ADMIN_EMAIL","admin@college.com").toLowerCase();
        if(name.isEmpty()||email.isEmpty()||email.equals(adminEmail)||password.length()<6||!List.of("student","driver").contains(role))
            return bad("Enter all required details, a valid email, a password with at least 6 characters, and select Student or Driver.",HttpStatus.BAD_REQUEST);
        if(find("users",Criteria.where("email").is(email))!=null) return bad("An account with this email already exists. Please sign in.",HttpStatus.CONFLICT);
        Document account=new Document("email",email).append("name",name).append("role",role);
        if(role.equals("student")) {
            String usn=s(body.get("usn")).toUpperCase(), mobile=s(body.get("mobile")), department=s(body.get("department")), semester=s(body.get("semester")), boarding=s(body.get("boardingPoint"));
            if(usn.isEmpty()||!mobile.matches("\\d{10,15}")||department.isEmpty()||semester.isEmpty()||!STOPS.contains(boarding))
                return bad("Enter USN, a valid 10-15 digit mobile number, department, semester and select a boarding point.",HttpStatus.BAD_REQUEST);
            if(find("users",Criteria.where("role").is("student").and("usn").is(usn))!=null) return bad("A student account with this USN already exists.",HttpStatus.CONFLICT);
            account.append("usn",usn).append("mobile",mobile).append("department",department).append("semester",semester).append("boardingPoint",boarding);
        } else {
            String reg=s(body.get("registrationNo")).toUpperCase(), mobile=s(body.get("mobile"));
            if(reg.isEmpty()||!mobile.matches("\\d{10,15}")) return bad("Enter the driver's registration number and a valid 10-15 digit mobile number.",HttpStatus.BAD_REQUEST);
            if(find("users",Criteria.where("role").is("driver").and("registrationNo").is(reg))!=null) return bad("A driver account with this registration number already exists.",HttpStatus.CONFLICT);
            account.append("registrationNo",reg).append("mobile",mobile);
        }
        String salt=CollegeBusApplication.randomSalt(); account.append("salt",salt).append("passwordHash",CollegeBusApplication.hashPassword(password,salt));
        mongo.insert(account,"users"); return ResponseEntity.status(HttpStatus.CREATED).body(message("Account created successfully. You can now sign in."));
    }

    @PostMapping("/api/login")
    public ResponseEntity<Map<String,Object>> login(@RequestBody Map<String,Object> body) throws Exception {
        String email=s(body.get("email")).toLowerCase(), password=s(body.get("password")), role=s(body.get("role"));
        Document user=find("users",Criteria.where("email").is(email));
        if(user==null||!role.equals(s(user.get("role")))||s(user.get("salt")).isEmpty()||!CollegeBusApplication.hashPassword(password,s(user.get("salt"))).equals(s(user.get("passwordHash"))))
            return bad("Email, password or selected login type is incorrect.",HttpStatus.UNAUTHORIZED);
        String token=UUID.randomUUID().toString(); sessions.put(token,email);
        Map<String,Object> out=publicUser(user); out.put("token",token); return ResponseEntity.ok(out);
    }

    @GetMapping("/api/me") public ResponseEntity<?> me(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,null); return e!=null?e:ResponseEntity.ok(publicUser(user));
    }

    @GetMapping("/api/student/dashboard") public ResponseEntity<?> studentDashboard(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"student"); if(e!=null)return e;
        String busNo=s(user.get("assignedBusNumber")); Document bus=busNo.isEmpty()?null:find("buses",Criteria.where("busNumber").is(busNo));
        List<Document> recent=busNo.isEmpty()?List.of():all("trip_updates",Criteria.where("busNumber").is(busNo),"updatedAt",Sort.Direction.DESC,1);
        boolean boarded=!busNo.isEmpty() && find("admin_events",Criteria.where("eventType").is("STUDENT_BOARDED").and("studentEmail").is(user.getString("email")).and("busNumber").is(busNo).and("dayKey").is(today()))!=null;
        Map<String,Object> out=publicUser(user); out.put("bus",busView(bus)); out.put("latestUpdate",recent.isEmpty()?null:updateView(recent.get(0)));
        out.put("boardingPoints",STOPS); out.put("mapStops",MAP_STOPS); out.put("collegeLocation",COLLEGE); out.put("boardedToday",boarded); return ResponseEntity.ok(out);
    }
    @PostMapping("/api/student/boarding-point") public ResponseEntity<?> saveBoardingPoint(HttpServletRequest req,@RequestBody Map<String,Object> body) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"student"); if(e!=null)return e;
        String stop=s(body.get("boardingPoint")); if(!STOPS.contains(stop))return bad("Choose a boarding point from the dropdown.",HttpStatus.BAD_REQUEST);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getObjectId("_id"))),new Update().set("boardingPoint",stop),"users"); return ResponseEntity.ok(message("Boarding point saved."));
    }
    @PostMapping("/api/student/boarded") public ResponseEntity<?> studentBoarded(HttpServletRequest req) {
        Document student=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(student,"student"); if(e!=null)return e;
        String busNo=s(student.get("assignedBusNumber")); if(busNo.isEmpty())return bad("You do not have an assigned bus. Please contact the administrator.",HttpStatus.BAD_REQUEST);
        Document bus=find("buses",Criteria.where("busNumber").is(busNo)); if(bus==null)return bad("Your assigned bus could not be found.",HttpStatus.NOT_FOUND);
        String day=today(); Criteria c=Criteria.where("eventType").is("STUDENT_BOARDED").and("studentEmail").is(student.getString("email")).and("busNumber").is(busNo).and("dayKey").is(day);
        if(find("admin_events",c)!=null)return ResponseEntity.ok(Map.of("message","Your boarding has already been recorded today.","alreadyRecorded",true));
        mongo.insert(new Document("eventType","STUDENT_BOARDED").append("studentName",s(student.get("name"))).append("studentEmail",s(student.get("email")))
            .append("usn",s(student.get("usn"))).append("busNumber",busNo).append("route",s(bus.get("route"))).append("boardingPoint",s(student.get("boardingPoint")))
            .append("createdAt",new Date()).append("dayKey",day),"admin_events");
        return ResponseEntity.ok(message("Your boarding confirmation has been sent to the administrator."));
    }
    @GetMapping("/api/student/notifications") public ResponseEntity<?> studentNotifications(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"student"); if(e!=null)return e;
        List<Map<String,Object>> result=new ArrayList<>();
        for(Document item:all("notifications",Criteria.where("studentEmail").is(user.getString("email")),"createdAt",Sort.Direction.DESC,50)) {
            Map<String,Object> n=new LinkedHashMap<>(); n.put("id",id(item)); n.put("title",item.getOrDefault("title","Update")); n.put("message",item.getOrDefault("message","")); n.put("kind",item.getOrDefault("kind","INFO"));
            Object created=item.get("createdAt"); n.put("createdAt",created instanceof Date?DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",Locale.ENGLISH).withZone(ZoneOffset.UTC).format(((Date)created).toInstant()):""); n.put("read",Boolean.TRUE.equals(item.get("read"))); result.add(n);
        }
        return ResponseEntity.ok(Map.of("notifications",result));
    }
    @PostMapping("/api/student/notifications/read") public ResponseEntity<?> markNotificationsRead(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"student"); if(e!=null)return e;
        mongo.updateMulti(Query.query(Criteria.where("studentEmail").is(user.getString("email"))),new Update().set("read",true),"notifications"); return ResponseEntity.ok(message("Notifications marked as read."));
    }
    @GetMapping("/api/driver/dashboard") public ResponseEntity<?> driverDashboard(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"driver"); if(e!=null)return e;
        Document bus=find("buses",Criteria.where("assignedDriverEmail").is(user.getString("email"))); Map<String,Object> out=publicUser(user); out.put("bus",busView(bus)); return ResponseEntity.ok(out);
    }
    @PostMapping("/api/driver/status") public ResponseEntity<?> driverStatus(HttpServletRequest req,@RequestBody Map<String,Object> body) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"driver"); if(e!=null)return e;
        String status=s(body.get("status")), reason=s(body.get("reason")); if(!List.of("ON_TIME","DELAYED").contains(status))return bad("Select On time or Delayed.",HttpStatus.BAD_REQUEST);
        if(status.equals("DELAYED")&&reason.isEmpty())return bad("Please enter the reason for the delay.",HttpStatus.BAD_REQUEST);
        Document bus=find("buses",Criteria.where("assignedDriverEmail").is(user.getString("email"))); if(bus==null)return bad("No bus is assigned to your driver account. Ask the administrator.",HttpStatus.BAD_REQUEST);
        String busNo=s(bus.get("busNumber")); mongo.insert(new Document("busNumber",busNo).append("route",s(bus.get("route"))).append("driverName",s(user.get("name"))).append("driverEmail",s(user.get("email"))).append("status",status).append("reason",status.equals("DELAYED")?reason:"").append("updatedAt",new Date()),"trip_updates");
        if(status.equals("DELAYED"))notifyBusStudents(busNo,"Bus delay alert","Bus "+busNo+" is delayed. Reason: "+reason,"ALERT");
        else notifyBusStudents(busNo,"Bus timing update","Bus "+busNo+" is reported on time.","INFO");
        return ResponseEntity.ok(message("Trip update and student notifications sent."));
    }
    @PostMapping("/api/driver/start-journey") public ResponseEntity<?> driverStartJourney(HttpServletRequest req) {
        Document user=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(user,"driver"); if(e!=null)return e;
        Document bus=find("buses",Criteria.where("assignedDriverEmail").is(user.getString("email"))); if(bus==null)return bad("No bus is assigned to your driver account. Ask the administrator.",HttpStatus.BAD_REQUEST);
        Date now=new Date(); String busNo=s(bus.get("busNumber")), route=s(bus.get("route")), driver=s(user.get("name")), email=s(user.get("email")), day=today();
        mongo.insert(new Document("busNumber",busNo).append("route",route).append("driverName",driver).append("driverEmail",email).append("status","JOURNEY_STARTED").append("reason","").append("updatedAt",now),"trip_updates");
        notifyBusStudents(busNo,"Bus journey started","Bus "+busNo+" has started its journey. Please check your boarding point and be ready.","SUCCESS");
        mongo.insert(new Document("eventType","JOURNEY_STARTED").append("busNumber",busNo).append("route",route).append("driverName",driver).append("driverEmail",email).append("createdAt",now).append("dayKey",day),"admin_events");
        return ResponseEntity.ok(message("Journey-start notification sent to the assigned students and administrator."));
    }

    @GetMapping("/api/admin/overview") public ResponseEntity<?> adminOverview(HttpServletRequest req) {
        Document admin=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(admin,"admin"); if(e!=null)return e;
        List<Map<String,Object>> busList=all("buses",new Criteria(),"busNumber",Sort.Direction.ASC,0).stream().map(this::busView).collect(Collectors.toList());
        Map<String,String> driverNames=new HashMap<>(); List<Map<String,Object>> drivers=new ArrayList<>();
        for(Document d:mongo.find(Query.query(Criteria.where("role").is("driver")),Document.class,"users")) {
            driverNames.put(s(d.get("email")),s(d.get("name"))); Map<String,Object> item=publicUser(d); Document assigned=find("buses",Criteria.where("assignedDriverEmail").is(d.getString("email"))); item.put("assignedBus",assigned==null?"":s(assigned.get("busNumber"))); drivers.add(item);
        }
        List<Map<String,Object>> students=new ArrayList<>(); for(Document st:all("users",Criteria.where("role").is("student"),"name",Sort.Direction.ASC,0)) {
            Map<String,Object> item=publicUser(st); item.put("id",id(st)); item.put("assignedBusNumber",st.getOrDefault("assignedBusNumber","")); item.put("assignedRoute",st.getOrDefault("assignedRoute","")); students.add(item);
        }
        for(Map<String,Object> b:busList)b.put("driverName",driverNames.getOrDefault(s(b.get("driverEmail")),""));
        List<Map<String,Object>> recent=all("trip_updates",new Criteria(),"updatedAt",Sort.Direction.DESC,30).stream().map(this::updateView).collect(Collectors.toList());
        List<Map<String,Object>> activity=new ArrayList<>();
        for(Document ev:all("admin_events",new Criteria(),"createdAt",Sort.Direction.DESC,50)) {
            Map<String,Object> a=new LinkedHashMap<>(); for(String k:List.of("eventType","studentName","usn","busNumber","route","boardingPoint","driverName"))a.put(k,ev.getOrDefault(k,""));
            Object created=ev.get("createdAt"); a.put("createdAt",created instanceof Date?DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",Locale.ENGLISH).withZone(ZoneOffset.UTC).format(((Date)created).toInstant()):""); activity.add(a);
        }
        return ResponseEntity.ok(Map.of("buses",busList,"students",students,"drivers",drivers,"updates",recent,"activity",activity,"studentCount",students.size(),"driverCount",drivers.size()));
    }
    @PostMapping("/api/admin/buses") public ResponseEntity<?> addBus(HttpServletRequest req,@RequestBody Map<String,Object> body) {
        Document admin=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(admin,"admin"); if(e!=null)return e;
        String busNo=s(body.get("busNumber")).toUpperCase(), route=s(body.get("route")); if(busNo.isEmpty()||route.isEmpty())return bad("Enter both a bus number and route.",HttpStatus.BAD_REQUEST);
        if(find("buses",Criteria.where("busNumber").is(busNo))!=null)return bad("Bus number "+busNo+" already exists. Enter a different bus number.",HttpStatus.CONFLICT);
        mongo.insert(new Document("busNumber",busNo).append("route",route).append("assignedDriverEmail","").append("active",true).append("createdAt",new Date()),"buses");
        return ResponseEntity.status(HttpStatus.CREATED).body(message("Bus "+busNo+" added successfully."));
    }
    @PostMapping("/api/admin/students/{studentId}/assign-bus") public ResponseEntity<?> assignBusToStudent(HttpServletRequest req,@PathVariable String studentId,@RequestBody Map<String,Object> body) {
        Document admin=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(admin,"admin"); if(e!=null)return e;
        String busId=s(body.get("busId")); if(!validObjectId(studentId))return bad("Invalid student id.",HttpStatus.BAD_REQUEST); if(!validObjectId(busId))return bad("Select a valid bus.",HttpStatus.BAD_REQUEST);
        Document student=mongo.findById(new ObjectId(studentId),Document.class,"users"), bus=mongo.findById(new ObjectId(busId),Document.class,"buses");
        if(student==null||!"student".equals(student.getString("role"))||bus==null)return bad("Student or bus was not found.",HttpStatus.NOT_FOUND);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(student.getObjectId("_id"))),new Update().set("assignedBusNumber",bus.get("busNumber")).set("assignedRoute",bus.get("route")),"users");
        createNotification(student,"Bus assigned","You have been assigned bus "+bus.get("busNumber")+" for route "+bus.get("route")+".","SUCCESS");
        return ResponseEntity.ok(message("Bus "+bus.get("busNumber")+" assigned to "+student.get("name")+". Student notification created."));
    }
    @PostMapping("/api/admin/buses/{busId}/assign") public ResponseEntity<?> assignBus(HttpServletRequest req,@PathVariable String busId,@RequestBody Map<String,Object> body) {
        Document admin=currentUser(req); ResponseEntity<Map<String,Object>> e=authError(admin,"admin"); if(e!=null)return e;
        if(!validObjectId(busId))return bad("Invalid bus id.",HttpStatus.BAD_REQUEST);
        String route=s(body.get("route")), email=s(body.get("driverEmail")).toLowerCase(); Document driver=find("users",Criteria.where("email").is(email).and("role").is("driver"));
        if(driver==null)return bad("Enter an existing driver account email.",HttpStatus.BAD_REQUEST);
        Document bus=mongo.findById(new ObjectId(busId),Document.class,"buses"); if(bus==null)return bad("Bus not found.",HttpStatus.NOT_FOUND);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(busId))),new Update().set("route",route).set("assignedDriverEmail",email),"buses");
        return ResponseEntity.ok(message("Bus and route assigned to driver."));
    }
}
