/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Simulated Disk, Printer and Keyboard
*/
package managers;

import engine.*;
import model.DeviceRequest;
import java.util.*;

// Disk heads use cylinders 0..199. SCAN starts upward and visits the end on a reversal.
public class DeviceManager extends QueuedIOManager {
   private static class Device {
      String id, type, state;
      int active, head, direction, movement, done, failures;
      long busy, idle, offline, queueArea, waits;
      ArrayList<Integer> queue = new ArrayList<Integer>();
      Device(String id, String type){ this.id = id; this.type = type; }
   }

   private static class Job {
      DeviceRequest item;
      String user, owner = "", reason = "";
      int start = -1, end = -1, distance, headBefore, via = -1;
      Job(DeviceRequest item, String user){ this.item = item; this.user = user; }
   }

   private static class Control {
      String action, target;
      int time;
      Control(String action, String target, int time){ this.action = action; this.target = target; this.time = time; }
   }

   private ArrayList<Device> devices = new ArrayList<Device>();
   private ArrayList<Job> inputs = new ArrayList<Job>();
   private ArrayList<Job> jobs = new ArrayList<Job>();
   private ArrayList<Control> controls = new ArrayList<Control>();

   public DeviceManager(EventLog log, SimClock clock){
      super("Device", "FCFS", log, clock);
      config.put("diskStartCylinder", "50");
      config.put("seekTicks", "1");
      devices.add(new Device("disk0", "disk"));
      devices.add(new Device("printer0", "printer"));
      devices.add(new Device("keyboard0", "keyboard"));
      reset();
   }

   public String[] getPolicies(){ return new String[]{"FCFS", "SSTF", "SCAN"}; }

   protected void validateSettings(Map<String,String> next){
      number(next.get("diskStartCylinder"), 0, 199);
      number(next.get("seekTicks"), 0, 100);
   }

   private static int findDevice(List<Device> list, String id){
      for(int i = 0; i < list.size(); i++) if(list.get(i).id.equals(id)) return i;
      throw new IllegalArgumentException("Unknown device " + id);
   }

   private Job parseJob(String id, String pid, String user, String target, Object service, Object cylinder, int arrival, List<Device> list){
      Device d = list.get(findDevice(list, target));
      int cyl = -1;
      if(d.type.equals("disk")) cyl = number(cylinder, 0, 199);
      else if(cylinder != null) throw new IllegalArgumentException("Cylinder applies only to disk");
      return new Job(new DeviceRequest(id, pid, target, arrival, ticks(service, false), cyl), user);
   }

   protected void readFixture(Map<?,?> data){
      ArrayList<Device> next = new ArrayList<Device>();
      Set<String> names = new HashSet<String>();
      for(Object value : list(data, "devices", 32)){
         Map<?,?> row = object(value);
         String id = word(row.get("id"));
         String type = word(row.get("type"));
         if(!Arrays.asList("disk","printer","keyboard").contains(type) || !names.add(id))
            throw new IllegalArgumentException("Invalid type or duplicate device " + id);
         next.add(new Device(id, type));
      }
      if(next.isEmpty()) throw new IllegalArgumentException("Add a device first");
      ArrayList<Job> nextJobs = new ArrayList<Job>();
      Set<String> ids = new HashSet<String>();
      for(Object value : list(data,"requests",1000)){
         Map<?,?> r = object(value);
         String id = word(r.get("id"));
         if(!ids.add(id)) throw new IllegalArgumentException("Duplicate request ID " + id);
         nextJobs.add(parseJob(id,word(r.get("pid")),word(r.get("user")),word(r.get("device")),r.get("service"),r.get("cylinder"),ticks(r.get("arrival"),true),next));
      }
      ArrayList<Control> nextControls = new ArrayList<Control>();
      for(Object value : list(data,"events",1000)){
         Map<?,?> r = object(value);
         String act = word(r.get("action"));
         String target = word(r.get("target"));
         if(act.equals("cancel")){
            if(!ids.contains(target)) throw new IllegalArgumentException("Unknown request " + target);
         } else {
            if(!Arrays.asList("offline","error","recover").contains(act)) throw new IllegalArgumentException("Unknown device event");
            findDevice(next,target);
         }
         nextControls.add(new Control(act,target,ticks(r.get("time"),true)));
      }
      devices = next;
      controls = nextControls;
      inputs = nextJobs;
   }

   private Job parseRequest(String id, String pid, String user, String value){
      if(value == null) throw new IllegalArgumentException("Missing device request");
      String[] fields = value.trim().split("\\s+");
      if(fields.length < 2 || fields.length > 3) throw new IllegalArgumentException("Expected: device service_ms [cylinder]");
      String cylinder = null;
      if(fields.length == 3) cylinder = fields[2];
      return parseJob(id,pid,user,fields[0],fields[1],cylinder,clock.getTime(),devices);
   }

   public void validateRequest(String value){ parseRequest("sample","sample","student",value); }
   public boolean request(String pid, String user, String value){ return submit("Process",pid,user,value); }
   public boolean requestParallel(String pid, String user, String value){ return submit("Parallel",pid,user,value); }

   private boolean submit(String owner, String pid, String user, String value){
      Job job = parseRequest("IO:" + serial,pid,user,value);
      if(!allowed(user,"device.use",job.item.getDeviceName())) return false;
      serial++;
      job.owner = owner;
      jobs.add(job);
      accept(jobs.size()-1);
      return true;
   }

   protected void clearRuntime(){
      jobs.clear();
      for(Device d : devices){
         d.active = -1;
         d.queue.clear();
         d.state = "AVAILABLE";
         d.head = configInt("diskStartCylinder");
         d.direction = 1;
         d.busy = d.idle = d.offline = d.queueArea = d.waits = 0;
         d.movement = d.done = d.failures = 0;
      }
   }

   protected void prepareEvents(){
      if(!loaded) return;
      for(int i = 0; i < controls.size(); i++) schedule(controls.get(i).time,SimulationController.ARRIVAL,"CONTROL",i);
      if(!config.get("mode").equals("fixture")) return;
      for(int i = 0; i < inputs.size(); i++) schedule(inputs.get(i).item.getArrival(),SimulationController.ARRIVAL,"ARRIVE",i);
   }

   public void advanceTo(int time){
      int dt = time - previousTime;
      for(Device d : devices){
         if(d.state.equals("BUSY")) d.busy += dt;
         else if(d.state.equals("AVAILABLE")) d.idle += dt;
         else d.offline += dt;
         d.queueArea += (long)dt * d.queue.size();
      }
      previousTime = time;
   }

   public boolean isEventValid(ScheduledEvent e){
      if(e.type.equals("COMPLETE")) return jobs.get(e.entity).item.getStatus().equals("ACTIVE");
      return true;
   }

   public void handleEvent(ScheduledEvent e){
      if(e.type.equals("ARRIVE")){
         Job input = inputs.get(e.entity);
         DeviceRequest s = input.item;
         if(!allowed(input.user,"device.use",s.getDeviceName())) return;
         Job copy = new Job(new DeviceRequest(s.getRequestId(),s.getPid(),s.getDeviceName(),s.getArrival(),s.getServiceTime(),s.getCylinder()),input.user);
         jobs.add(copy);
         accept(jobs.size()-1);
      } else if(e.type.equals("START")) start(devices.get(e.entity));
      else if(e.type.equals("COMPLETE")) finish(e.entity,"COMPLETED","interrupt");
      else control(controls.get(e.entity));
   }

   private void accept(int index){
      Job j = jobs.get(index);
      int device = findDevice(devices,j.item.getDeviceName());
      Device d = devices.get(device);
      logEvent("REQUEST",j.item.getRequestId(),d.id,"NEW","QUEUED","OK",0,j.item.getPid());
      if(d.state.equals("OFFLINE") || d.state.equals("ERROR")){
         finish(index,"FAILED",d.state);
         return;
      }
      d.queue.add(index);
      schedule(clock.getTime(),SimulationController.SCHEDULING,"START",device);
   }

   private int choose(Device d){
      if(!d.type.equals("disk") || config.get("policy").equals("FCFS")) return 0;
      int best = -1, distance = Integer.MAX_VALUE;
      for(int i = 0; i < d.queue.size(); i++){
         int delta = jobs.get(d.queue.get(i)).item.getCylinder() - d.head;
         if(config.get("policy").equals("SCAN") && delta * d.direction < 0) continue;
         if(Math.abs(delta) < distance){ best = i; distance = Math.abs(delta); }
      }
      return best;
   }

   private void start(Device d){
      if(!d.state.equals("AVAILABLE") || d.queue.isEmpty()) return;
      int oldHead = d.head, turn = -1, distance = 0;
      int chosen = choose(d);
      if(chosen == -1){
         turn = d.direction == 1 ? 199 : 0;
         d.direction *= -1;
         // Every remaining request is on the return sweep: serve the nearest to its turning point.
         d.head = turn;
         chosen = choose(d);
         d.head = oldHead;
      }
      int index = d.queue.remove(chosen);
      Job j = jobs.get(index);
      if(d.type.equals("disk")){
         distance = Math.abs(oldHead-j.item.getCylinder());
         if(turn >= 0) distance = Math.abs(oldHead-turn) + Math.abs(turn-j.item.getCylinder());
      }
      j.distance = distance;
      j.via = turn;
      j.headBefore = oldHead;
      j.start = clock.getTime();
      j.item.setStatus("ACTIVE");
      d.state = "BUSY";
      d.active = index;
      int duration = j.item.getServiceTime() + distance * configInt("seekTicks");
      if(duration > Integer.MAX_VALUE - j.start){
         finish(index,"FAILED","CLOCK_LIMIT");
         return;
      }
      logEvent("START",j.item.getRequestId(),d.id,"QUEUED","ACTIVE","OK",duration,j.item.getPid());
      schedule(j.start+duration,SimulationController.COMPLETION,"COMPLETE",index);
   }

   private void finish(int index, String outcome, String reason){
      Job j = jobs.get(index);
      int device = findDevice(devices,j.item.getDeviceName());
      Device d = devices.get(device);
      String before = j.item.getStatus();
      j.reason = reason;
      j.end = clock.getTime();
      j.item.setStatus(outcome);
      if(d.active == index){
         d.active = -1;
         if(d.state.equals("BUSY")) d.state = "AVAILABLE";
      } else d.queue.remove(Integer.valueOf(index));
      if(outcome.equals("COMPLETED")){
         d.done++;
         d.waits += j.start-j.item.getArrival();
         if(d.type.equals("disk")){
            d.movement += j.distance;
            d.head = j.item.getCylinder();
         }
      } else if(outcome.equals("FAILED")) d.failures++;
      logEvent("INTERRUPT",j.item.getRequestId(),d.id,before,outcome,outcome,0,j.item.getPid()+" "+reason);
      completed(j.owner,j.item.getPid());
      if(!d.queue.isEmpty() && d.state.equals("AVAILABLE")) schedule(j.end,SimulationController.SCHEDULING,"START",device);
   }

   private void control(Control c){
      if(c.action.equals("cancel")){
         for(int i = 0; i < jobs.size(); i++){
            DeviceRequest j = jobs.get(i).item;
            if(j.getRequestId().equals(c.target) && (j.getStatus().equals("QUEUED") || j.getStatus().equals("ACTIVE"))){
               finish(i,"CANCELED","cancel request");
               return;
            }
         }
         return;
      }
      Device d = devices.get(findDevice(devices,c.target));
      String old = d.state;
      if(c.action.equals("recover")){
         if(!old.equals("OFFLINE") && !old.equals("ERROR")) return;
         d.state = "AVAILABLE";
      } else {
         d.state = c.action.equals("offline") ? "OFFLINE" : "ERROR";
         if(d.active != -1) finish(d.active,"FAILED",d.state);
         while(!d.queue.isEmpty()) finish(d.queue.get(0),"FAILED",d.state);
      }
      logEvent("STATE",d.id,c.action,old,d.state,"OK",0,"Device control");
   }

   public String[] getTableHeaders(){ return new String[]{"Device","Type","State","Active","Queued","Head","Seek (cyl)","Util %","Done/ms","Avg queue","Avg wait ms","Failed","Idle ms","Offline/error ms"}; }
   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(Device d : devices){
         String active = "-";
         if(d.active >= 0) active = jobs.get(d.active).item.getRequestId();
         String head = d.type.equals("disk") ? ""+d.head : "-";
         rows.add(new String[]{d.id,d.type,d.state,active,""+d.queue.size(),head,""+d.movement,ratio(d.busy*100.0,previousTime),ratio(d.done*10.0,previousTime),ratio(d.queueArea,previousTime),ratio(d.waits,d.done*10.0),""+d.failures,ms((int)d.idle),ms((int)d.offline)});
      }
      return rows;
   }

   public String[] getHistoryHeaders(){ return new String[]{"ID","PID","Device","Arrival ms","Start ms","End ms","Wait ms","Service ms","Outcome","Reason","Start cyl","Target cyl","Turn cyl"}; }
   public ArrayList<String[]> getHistoryRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(Job j : jobs){
         DeviceRequest r = j.item;
         int until = j.end < 0 ? clock.getTime() : j.end;
         int wait = (j.start < 0 ? until : j.start)-r.getArrival();
         rows.add(new String[]{r.getRequestId(),r.getPid(),r.getDeviceName(),ms(r.getArrival()),ms(j.start),ms(j.end),ms(wait),ms(j.start<0 ? 0 : until-j.start),r.getStatus(),j.reason,j.start<0 || r.getCylinder()<0 ? "-" : ""+j.headBefore,""+r.getCylinder(),""+j.via});
      }
      return rows;
   }

   public HashMap<String,String> metrics(){
      HashMap<String,String> values = new LinkedHashMap<String,String>();
      int done = 0, failures = 0, seek = 0, canceled = 0;
      for(Device d : devices){ done += d.done; failures += d.failures; seek += d.movement; }
      for(Job j : jobs) if(j.item.getStatus().equals("CANCELED")) canceled++;
      values.put("completed (count)",""+done);
      values.put("failed (count)",""+failures);
      values.put("canceled (count)",""+canceled);
      values.put("disk travel (cylinders)",""+seek);
      return values;
   }
}
