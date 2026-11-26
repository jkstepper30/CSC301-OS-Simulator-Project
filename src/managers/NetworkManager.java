/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Simulated Packet Routing and Link Service
*/
package managers;

import engine.*;
import model.Packet;
import java.util.*;

public class NetworkManager extends QueuedIOManager {
   private static class Link {
      String id, from, to;
      int rate, delay, capacity, active, peak;
      long bytes, busy, queueArea;
      boolean up;
      ArrayList<Integer> queue = new ArrayList<Integer>();
      Link(String id, String from, String to, int rate, int delay, int capacity){
         this.id = id;
         this.from = from;
         this.to = to;
         this.rate = rate;
         this.delay = delay;
         this.capacity = capacity;
      }
      String neighbor(String node){
         if(node.equals(from)) return to;
         if(node.equals(to)) return from;
         return null;
      }
   }

   private static class Trip {
      Packet packet;
      String pid, user, owner = "", node, reason = "";
      ArrayList<String> route = new ArrayList<String>();
      ArrayList<String> traveled = new ArrayList<String>();
      int left, end = -1, link = -1;
      Trip(Packet packet, String pid, String user){
         this.packet = packet;
         this.pid = pid;
         this.user = user;
         left = packet.getTtl();
         node = packet.getSource();
         route.add(node);
      }
   }

   private static class Change {
      int at, link;
      boolean up;
      Change(int at, int link, boolean up){ this.at = at; this.link = link; this.up = up; }
   }

   private ArrayList<String> nodes = new ArrayList<String>();
   private ArrayList<Link> links = new ArrayList<Link>();
   private ArrayList<Trip> inputs = new ArrayList<Trip>();
   private ArrayList<Change> changes = new ArrayList<Change>();
   private ArrayList<Trip> trips = new ArrayList<Trip>();
   private int delivered, dropped, lastDelay;
   private long deliveredBytes, delays, jitter;

   public NetworkManager(EventLog log, SimClock clock){
      super("Network","FIFO",log,clock);
      Collections.addAll(nodes,"A","B","C");
      links.add(new Link("AB","A","B",100,1,2));
      links.add(new Link("BC","B","C",100,1,2));
      reset();
   }

   public String[] getPolicies(){ return new String[]{"FIFO","Priority queuing"}; }
   protected void validateSettings(Map<String,String> next){ }

   private static Trip makeTrip(String id, String pid, String user, String from, String to,
                                Object bytes, Object priority, Object ttl, int time, List<String> names){
      if(!names.contains(from) || !names.contains(to)) throw new IllegalArgumentException("Unknown packet endpoint");
      Packet pkt = new Packet(id,from,to,number(bytes,1,65535),number(priority,0,255),time,number(ttl,0,255));
      return new Trip(pkt,pid,user);
   }

   protected void readFixture(Map<?,?> data){
      ArrayList<String> names = new ArrayList<String>();
      for(Object value : list(data,"nodes",32)){
         String name = word(value);
         if(names.contains(name)) throw new IllegalArgumentException("Duplicate node " + name);
         names.add(name);
      }
      if(names.size() < 3) throw new IllegalArgumentException("Supply at least three nodes");
      ArrayList<Link> wires = new ArrayList<Link>();
      ArrayList<String> ids = new ArrayList<String>();
      for(Object value : list(data,"links",128)){
         Map<?,?> r = object(value);
         String id = word(r.get("id")), from = word(r.get("from")), to = word(r.get("to"));
         if(ids.contains(id) || !names.contains(from) || !names.contains(to) || from.equals(to))
            throw new IllegalArgumentException("Invalid link " + id);
         ids.add(id);
         wires.add(new Link(id,from,to,number(r.get("bytesPerMs"),1,1000000),
               ticks(r.get("delay"),true),number(r.get("buffer"),0,1000)));
      }
      if(wires.isEmpty()) throw new IllegalArgumentException("Supply at least one link");
      ArrayList<Trip> next = new ArrayList<Trip>();
      HashSet<String> packetIds = new HashSet<String>();
      for(Object value : list(data,"packets",1000)){
         Map<?,?> r = object(value);
         String id = word(r.get("id"));
         if(!packetIds.add(id)) throw new IllegalArgumentException("Duplicate packet " + id);
         next.add(makeTrip(id,word(r.get("pid")),word(r.get("user")),word(r.get("from")),word(r.get("to")),
               r.get("bytes"),r.get("priority"),r.get("ttl"),ticks(r.get("arrival"),true),names));
      }
      ArrayList<Change> events = new ArrayList<Change>();
      for(Object value : list(data,"events",1000)){
         Map<?,?> r = object(value);
         int link = ids.indexOf(word(r.get("target")));
         String action = word(r.get("action"));
         if(link < 0 || !(action.equals("down") || action.equals("up"))) throw new IllegalArgumentException("Invalid link event");
         events.add(new Change(ticks(r.get("time"),true),link,action.equals("up")));
      }
      nodes = names;
      links = wires;
      inputs = next;
      changes = events;
   }

   private Trip parseRequest(String id, String pid, String user, String value){
      if(value == null) throw new IllegalArgumentException("Missing network request");
      String[] fields = value.trim().split("\\s+");
      if(fields.length != 5) throw new IllegalArgumentException("Expected: source destination bytes priority ttl");
      return makeTrip(id,pid,user,fields[0],fields[1],fields[2],fields[3],fields[4],clock.getTime(),nodes);
   }
   public void validateRequest(String value){ parseRequest("sample","sample","student",value); }
   public boolean request(String pid, String user, String value){ return submit("Process",pid,user,value); }
   public boolean requestParallel(String task, String user, String value){ return submit("Parallel",task,user,value); }

   private boolean submit(String owner, String pid, String user, String value){
      Trip t = parseRequest("PK:"+serial,pid,user,value);
      if(!allowed(user,"network.send",t.packet.getDestination())) return false;
      serial++;
      t.owner = owner;
      inject(t);
      return true;
   }

   protected void clearRuntime(){
      trips.clear();
      delivered = dropped = 0;
      deliveredBytes = delays = jitter = 0;
      lastDelay = -1;
      for(Link l : links){
         l.active = -1;
         l.queue.clear();
         l.up = true;
         l.bytes = l.busy = l.queueArea = l.peak = 0;
      }
   }

   protected void prepareEvents(){
      if(!loaded) return;
      for(int i = 0; i < changes.size(); i++) schedule(changes.get(i).at,SimulationController.ARRIVAL,"LINK",i);
      if(!config.get("mode").equals("fixture")) return;
      for(int i = 0; i < inputs.size(); i++) schedule(inputs.get(i).packet.getCreationTime(),SimulationController.ARRIVAL,"INJECT",i);
   }

   public void advanceTo(int time){
      int dt = time - previousTime;
      for(Link l : links){
         if(l.active >= 0) l.busy += dt;
         l.queueArea += (long)dt * l.queue.size();
      }
      previousTime = time;
   }

   public boolean isEventValid(ScheduledEvent e){
      if(e.type.equals("SENT")) return trips.get(e.entity).packet.getStatus().equals("TRANSMITTING");
      return true;
   }

   public void handleEvent(ScheduledEvent e){
      if(e.type.equals("INJECT")){
         Trip input = inputs.get(e.entity);
         Packet p = input.packet;
         if(!allowed(input.user,"network.send",p.getDestination())) return;
         Packet copy = new Packet(p.getPacketId(),p.getSource(),p.getDestination(),p.getSize(),p.getPriority(),p.getCreationTime(),p.getTtl());
         inject(new Trip(copy,input.pid,input.user));
      } else if(e.type.equals("LINK")) change(changes.get(e.entity));
      else if(e.type.equals("START")) start(e.entity);
      else if(e.type.equals("SENT")) sent(e.entity);
      else if(e.type.equals("HOP")){
         Trip t = trips.get(e.entity);
         t.node = links.get(t.link).neighbor(t.node);
         t.route.add(t.node);
         t.traveled.add(links.get(t.link).id);
         t.left--;
         forward(e.entity);
      }
   }

   private void inject(Trip t){
      trips.add(t);
      logEvent("INJECT",t.packet.getPacketId(),t.node,"","CREATED","OK",0,t.pid);
      forward(trips.size()-1);
   }

   // Breadth-first search returns the first link on a shortest available loop-free path.
   // Ties follow fixture link order. Routing is repeated at each hop.
   private int nextLink(Trip t){
      ArrayList<String> pending = new ArrayList<String>();
      HashMap<String,Integer> first = new HashMap<String,Integer>();
      pending.add(t.node);
      for(int i = 0; i < pending.size(); i++){
         String node = pending.get(i);
         for(int j = 0; j < links.size(); j++){
            Link l = links.get(j);
            String neighbor = l.neighbor(node);
            if(!l.up || neighbor == null || t.route.contains(neighbor) || first.containsKey(neighbor)) continue;
            int step = i == 0 ? j : first.get(node);
            if(neighbor.equals(t.packet.getDestination())) return step;
            first.put(neighbor,step);
            pending.add(neighbor);
         }
      }
      return -1;
   }

   private void forward(int index){
      Trip t = trips.get(index);
      if(t.node.equals(t.packet.getDestination())){ finish(index,"DELIVERED","destination"); return; }
      if(t.left == 0){ finish(index,"DROPPED","TTL"); return; }
      int step = nextLink(t);
      if(step < 0){ finish(index,"DROPPED","UNREACHABLE"); return; }
      Link l = links.get(step);
      int slots = l.capacity;
      if(l.active < 0) slots++;
      if(l.queue.size() >= slots){ finish(index,"DROPPED","BUFFER_FULL"); return; }
      t.link = step;
      String before = t.packet.getStatus();
      t.packet.setStatus("QUEUED");
      l.queue.add(index);
      int waiting = l.queue.size();
      if(l.active < 0) waiting--;
      l.peak = Math.max(l.peak,waiting);
      logEvent("QUEUE",t.packet.getPacketId(),l.id,before,"QUEUED","OK",0,t.pid+" at "+t.node);
      schedule(clock.getTime(),SimulationController.SCHEDULING,"START",step);
   }

   private void start(int link){
      Link l = links.get(link);
      if(!l.up || l.active >= 0 || l.queue.isEmpty()) return;
      int chosen = 0;
      if(config.get("policy").equals("Priority queuing")){
         for(int i = 1; i < l.queue.size(); i++){
            if(trips.get(l.queue.get(i)).packet.getPriority() < trips.get(l.queue.get(chosen)).packet.getPriority()) chosen = i;
         }
      }
      int index = l.queue.remove(chosen);
      Trip t = trips.get(index);
      l.active = index;
      t.packet.setStatus("TRANSMITTING");
      int duration = (t.packet.getSize()*10+l.rate-1)/l.rate;
      if((long)duration+l.delay > Integer.MAX_VALUE-clock.getTime()){
         l.active = -1;
         finish(index,"DROPPED","CLOCK_LIMIT");
         if(!l.queue.isEmpty()) schedule(clock.getTime(),SimulationController.SCHEDULING,"START",link);
         return;
      }
      logEvent("TRANSMIT",t.packet.getPacketId(),l.id,"QUEUED","TRANSMITTING","OK",duration,t.pid);
      schedule(Math.addExact(clock.getTime(),duration),SimulationController.COMPLETION,"SENT",index);
   }

   private void sent(int index){
      Trip t = trips.get(index);
      Link l = links.get(t.link);
      l.active = -1;
      l.bytes += t.packet.getSize();
      t.packet.setStatus("PROPAGATING");
      logEvent("SEND",t.packet.getPacketId(),l.id,"TRANSMITTING","PROPAGATING","OK",l.delay,t.pid);
      schedule(Math.addExact(clock.getTime(),l.delay),SimulationController.ARRIVAL,"HOP",index);
      if(!l.queue.isEmpty()) schedule(clock.getTime(),SimulationController.SCHEDULING,"START",t.link);
   }

   private void change(Change c){
      Link l = links.get(c.link);
      if(l.up == c.up) return;
      l.up = c.up;
      String state = l.up ? "UP" : "DOWN";
      logEvent("LINK",l.id,"state",l.up ? "DOWN" : "UP",state,"OK",0,"Simulated link "+state);
      if(!l.up){
         if(l.active >= 0){ int index = l.active; l.active = -1; finish(index,"DROPPED","LINK_DOWN"); }
         while(!l.queue.isEmpty()) finish(l.queue.remove(0),"DROPPED","LINK_DOWN");
      }
   }

   private void finish(int index, String result, String reason){
      Trip t = trips.get(index);
      String before = t.packet.getStatus();
      t.packet.setStatus(result);
      t.end = clock.getTime();
      t.reason = reason;
      if(result.equals("DELIVERED")){
         delivered++;
         int delay = t.end-t.packet.getCreationTime();
         if(lastDelay >= 0) jitter += Math.abs(delay-lastDelay);
         lastDelay = delay;
         delays += delay;
         deliveredBytes += t.packet.getSize();
      } else dropped++;
      logEvent(result,t.packet.getPacketId(),t.node,before,result,reason,0,t.pid+" "+String.join(">",t.route));
      completed(t.owner,t.pid);
   }

   public String[] getNodes(){ return nodes.toArray(new String[0]); }
   public String[] getTableHeaders(){ return new String[]{"Link","From","To","Bytes/ms","Delay ms","Buffer","Status","Active","Queue","Util %","Sent bytes","Peak queue","Mean queue"}; }
   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(Link l : links){
         String active = l.active < 0 ? "-" : trips.get(l.active).packet.getPacketId();
         rows.add(new String[]{l.id,l.from,l.to,""+l.rate,ms(l.delay),""+l.capacity,l.up?"UP":"DOWN",active,
               ""+l.queue.size(),ratio(l.busy*100.0,previousTime),""+l.bytes,""+l.peak,ratio(l.queueArea,previousTime)});
      }
      return rows;
   }

   public String[] getHistoryHeaders(){ return new String[]{"Packet","PID","From","To","Bytes","Priority","Arrival ms","TTL","TTL left","End ms","Delay ms","Status","Route","Reason","Links traveled"}; }
   public ArrayList<String[]> getHistoryRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(Trip t : trips){
         Packet p = t.packet;
         int age = (t.end < 0 ? clock.getTime() : t.end)-p.getCreationTime();
         rows.add(new String[]{p.getPacketId(),t.pid,p.getSource(),p.getDestination(),""+p.getSize(),""+p.getPriority(),
               ms(p.getCreationTime()),""+p.getTtl(),""+t.left,ms(t.end),ms(age),p.getStatus(),String.join(">",t.route),t.reason,String.join(">",t.traveled)});
      }
      return rows;
   }

   public HashMap<String,String> metrics(){
      HashMap<String,String> values = new LinkedHashMap<String,String>();
      values.put("sent (packets)",""+trips.size());
      values.put("delivered (packets)",""+delivered);
      values.put("dropped (packets)",""+dropped);
      int queued = 0;
      for(Link l : links) queued += l.queue.size();
      values.put("queued (packets)",""+queued);
      values.put("delivery (%)",ratio(100.0*delivered,trips.size()));
      values.put("drop (%)",ratio(100.0*dropped,trips.size()));
      values.put("throughput (bytes/ms)",ratio(10.0*deliveredBytes,previousTime));
      values.put("mean delivery delay (ms)",ratio(delays,10.0*delivered));
      values.put("mean delay jitter (ms)",ratio(jitter,10.0*Math.max(0,delivered-1)));
      for(String node : nodes){
         int sent = 0, received = 0;
         long sentBytes = 0, receivedBytes = 0;
         for(Trip t : trips){
            if(node.equals(t.packet.getSource())){ sent++; sentBytes += t.packet.getSize(); }
            if(node.equals(t.packet.getDestination()) && t.packet.getStatus().equals("DELIVERED")){
               received++;
               receivedBytes += t.packet.getSize();
            }
         }
         values.put(node+" sent / received",sent+" / "+received);
         values.put(node+" bytes sent / received",sentBytes+" / "+receivedBytes);
      }
      return values;
   }
}
