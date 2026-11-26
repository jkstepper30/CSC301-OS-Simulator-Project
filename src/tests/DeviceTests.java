/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Device Scheduling and Recovery Tests
*/
package tests;

import engine.*;
import managers.DeviceManager;
import java.util.*;

public class DeviceTests {
   private static void check(List<TestRunner.TestResult> out, String name, Object expected, Object actual){
      out.add(new TestRunner.TestResult("Device",name,""+expected,""+actual));
   }

   private static String[] row(List<String[]> list, String id){
      for(String[] r : list) if(r[0].equals(id)) return r;
      throw new IllegalStateException("Missing row "+id);
   }

   public static ArrayList<TestRunner.TestResult> runAll(){
      ArrayList<TestRunner.TestResult> out = new ArrayList<TestRunner.TestResult>();
      SimulationController sim = new SimulationController();
      DeviceManager d = new DeviceManager(sim.getLog(),sim.getClock());
      sim.addManager(d);
      try {
         boolean loaded = d.load("data/m4/devices.json");
         check(out,"Load 12-request fixture",true,loaded);
         if(!loaded) return out;
         String[] policies = {"FCFS","SSTF","SCAN"};
         int[] travel = {130,110,328};
         String[] last = {"17","15","36.8"};
         for(int i = 0; i < policies.length; i++){
            HashMap<String,String> settings = new HashMap<String,String>();
            settings.put("policy",policies[i]);
            d.configure(settings);
            d.run(1000);
            ArrayList<String[]> jobs = d.getHistoryRows();
            check(out,policies[i]+" disk cylinders traveled",travel[i],d.metrics().get("disk travel (cylinders)"));
            check(out,policies[i]+" disk finish (ms)",last[i],row(jobs,"D4")[5]);
            check(out,policies[i]+" completed / failed / canceled","8 / 3 / 1",d.metrics().get("completed (count)")+" / "+d.metrics().get("failed (count)")+" / "+d.metrics().get("canceled (count)"));
            check(out,policies[i]+" keyboard stays FCFS","2.5",row(jobs,"K3")[5]);
            if(i == 0){
               String[] disk = row(d.getTableRows(),"disk0");
               check(out,"Disk utilization / mean wait / mean queue","100.000 / 6.250 / 1.471",disk[7]+" / "+disk[10]+" / "+disk[9]);
               check(out,"Failed active printer consumed 1 ms","1",row(jobs,"PR1")[7]);
               check(out,"Queued printer failed without servicing","0",row(jobs,"PR2")[7]);
               check(out,"Arrival to failed printer","ERROR",row(jobs,"PR3")[9]);
               check(out,"Recovery before same-time request","3",row(jobs,"PR4")[5]);
               check(out,"Keyboard canceled while waiting","CANCELED",row(jobs,"K2")[8]);
               check(out,"Keyboard offline duration","0.4",row(d.getTableRows(),"keyboard0")[13]);
            }
            if(i == 1) check(out,"SSTF tie favors earlier queue entry","0",row(jobs,"D2")[4]);
            if(i == 2) check(out,"SCAN reverses at cylinder 199","199",row(jobs,"D2")[12]);
         }
         String log = sim.getLog().toCsv();
         sim.reset();
         d.run(1000);
         check(out,"Reset repeats complete event log",true,log.equals(sim.getLog().toCsv()));
         String source = d.getInputSource();
         check(out,"Reject cylinder 200",false,d.loadText(source.replace("\"cylinder\":80","\"cylinder\":200")));
         check(out,"Rejected load keeps request history",12,d.getHistoryRows().size());
         check(out,"Rejected load keeps source",true,d.getInputSource().equals(source));
         sim.reset();
         d.step(1000);
         check(out,"One timestamp starts the three independent devices","BUSY",row(d.getTableRows(),"disk0")[2]);
         check(out,"Disk queue at initial dispatch","3",row(d.getTableRows(),"disk0")[4]);
      } catch(RuntimeException ex){ check(out,"Device scenario executed","success",ex.toString()); }
      return out;
   }
}
