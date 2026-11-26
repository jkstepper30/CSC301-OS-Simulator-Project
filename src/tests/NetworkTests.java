/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Network Timing, Queue and Failure Tests
*/
package tests;

import engine.*;
import managers.NetworkManager;
import java.util.*;

public class NetworkTests {
   private static void check(List<TestRunner.TestResult> out, String name, Object expected, Object actual){
      out.add(new TestRunner.TestResult("Network",name,""+expected,""+actual));
   }

   private static String[] row(List<String[]> list, String id){
      for(String[] r : list) if(r[0].equals(id)) return r;
      throw new IllegalStateException("Missing packet or link "+id);
   }

   // One link, two waiting slots. The first packet is already in service when the other two arrive.
   private static String queueFixture(){
      return """
         {"nodes":["A","B","C"],
          "links":[{"id":"AB","from":"A","to":"B","bytesPerMs":100,"delay":0.1,"buffer":2}],
          "packets":[
            {"id":"P1","pid":"T1","user":"student","from":"A","to":"B","bytes":100,"arrival":0,"priority":5,"ttl":1},
            {"id":"P2","pid":"T2","user":"student","from":"A","to":"B","bytes":100,"arrival":0.1,"priority":8,"ttl":1},
            {"id":"P3","pid":"T3","user":"student","from":"A","to":"B","bytes":100,"arrival":0.2,"priority":1,"ttl":1}],
          "events":[]}
         """;
   }

   public static ArrayList<TestRunner.TestResult> runAll(){
      ArrayList<TestRunner.TestResult> out = new ArrayList<TestRunner.TestResult>();
      SimulationController sim = new SimulationController();
      NetworkManager n = new NetworkManager(sim.getLog(),sim.getClock());
      sim.addManager(n);
      try {
         boolean loaded = n.load("data/m4/network.json");
         check(out,"Load diamond topology and faults",true,loaded);
         if(!loaded) return out;
         n.run(1000);
         ArrayList<String[]> trips = n.getHistoryRows();
         check(out,"Competing shortest routes use declared link order","A>B>D",row(trips,"N1")[12]);
         check(out,"Arrival after failure takes alternate path","A>C>D",row(trips,"N5")[12]);
         check(out,"Route restored after recovery","A>B>D",row(trips,"N8")[12]);
         check(out,"Two-hop delivery times (ms)","2.2 / 3.8 / 7.2",row(trips,"N1")[9]+" / "+row(trips,"N5")[9]+" / "+row(trips,"N8")[9]);
         check(out,"Link failure drops active and queued packets","LINK_DOWN / LINK_DOWN",row(trips,"N2")[13]+" / "+row(trips,"N3")[13]);
         check(out,"Full buffer rejected","BUFFER_FULL",row(trips,"N4")[13]);
         check(out,"One-hop TTL expires before destination","TTL / A>C",row(trips,"N6")[13]+" / "+row(trips,"N6")[12]);
         check(out,"Disconnected source reports unreachable","UNREACHABLE",row(trips,"N7")[13]);
         HashMap<String,String> m = n.metrics();
         check(out,"Three delivered and five dropped","3 / 5",m.get("delivered (packets)")+" / "+m.get("dropped (packets)"));
         check(out,"Delivery percentage","37.500",m.get("delivery (%)"));
         check(out,"Mean delivered delay and jitter (ms)","2.200 / 0.000",m.get("mean delivery delay (ms)")+" / "+m.get("mean delay jitter (ms)"));
         check(out,"Delivered throughput (bytes/ms)","41.667",m.get("throughput (bytes/ms)"));
         String[] ab = row(n.getTableRows(),"AB");
         check(out,"Link busy fraction includes interrupted transmission","34.722",ab[9]);
         check(out,"Completed link bytes / peak waiting","200 / 2",ab[10]+" / "+ab[11]);
         check(out,"Node A bytes injected","800 / 0",m.get("A bytes sent / received"));
         check(out,"Node D bytes delivered","0 / 300",m.get("D bytes sent / received"));
         String log = sim.getLog().toCsv();
         sim.reset();
         n.run(1000);
         check(out,"Reset replays the same events",true,log.equals(sim.getLog().toCsv()));
         String source = n.getInputSource();
         check(out,"Reject nonpositive bandwidth",false,n.loadText(source.replace("\"bytesPerMs\":100","\"bytesPerMs\":0")));
         check(out,"Rejected import retains successful run",8,n.getHistoryRows().size());

         n.loadText(queueFixture());
         n.run(1000);
         trips = n.getHistoryRows();
         check(out,"FIFO packet completion times","1.1 / 2.1 / 3.1",row(trips,"P1")[9]+" / "+row(trips,"P2")[9]+" / "+row(trips,"P3")[9]);
         HashMap<String,String> settings = new HashMap<String,String>();
         settings.put("policy","Priority queuing");
         n.configure(settings);
         n.run(1000);
         trips = n.getHistoryRows();
         check(out,"Priority is nonpreemptive and serves P3 before P2","1.1 / 2.1 / 3.1",row(trips,"P1")[9]+" / "+row(trips,"P3")[9]+" / "+row(trips,"P2")[9]);
         check(out,"Unequal delays give nonzero mean jitter","0.950",n.metrics().get("mean delay jitter (ms)"));
         n.loadText(queueFixture().replace("\"buffer\":2","\"buffer\":0"));
         n.run(1000);
         check(out,"Zero waiting slots still permit initial service","1",n.metrics().get("delivered (packets)"));
      } catch(RuntimeException ex){ check(out,"Network scenario executed","success",ex.toString()); }
      return out;
   }
}
