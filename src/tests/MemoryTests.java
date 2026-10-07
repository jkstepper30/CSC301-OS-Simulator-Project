package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import managers.MemoryManager;

import java.util.ArrayList;
import java.util.HashMap;

// tests for reading trace.txt and working out page numbers
public class MemoryTests {

   static final String G = "Memory";

   static MemoryManager fresh(){
      return new MemoryManager(new EventLog(), new SimClock());
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // address parsing
      r.add(new TestResult(G, "hex 0x10A0 = 4256", "4256", "" + MemoryManager.parseAddress("0x10A0")));
      r.add(new TestResult(G, "decimal 4096", "4096", "" + MemoryManager.parseAddress("4096")));
      r.add(new TestResult(G, "bad hex gives -1", "-1", "" + MemoryManager.parseAddress("0xZZ")));
      r.add(new TestResult(G, "negative gives -1", "-1", "" + MemoryManager.parseAddress("-12")));

      // page number = address // page size
      MemoryManager mm = fresh();
      r.add(new TestResult(G, "0x10A0 is page 16 (256 byte pages)", "16", "" + mm.pageNumber(0x10A0)));
      r.add(new TestResult(G, "0x00FF is page 0 (boundary)", "0", "" + mm.pageNumber(0x00FF)));
      r.add(new TestResult(G, "0x0100 is page 1 (boundary)", "1", "" + mm.pageNumber(0x0100)));

      // loading
      r.add(new TestResult(G, "baseline trace loads", "true", "" + mm.load("data/baseline/trace_baseline.txt")));
      r.add(new TestResult(G, "baseline has 10 references", "10", "" + mm.getReferences().size()));
      r.add(new TestResult(G, "bad trace rejected", "false", "" + fresh().load("data/invalid/trace_bad_address.txt")));

      MemoryManager mixed = fresh();
      mixed.load("data/samples/trace_decimal_mixed.txt");
      r.add(new TestResult(G, "pid read from \"P2 4096\"", "P2", mixed.getReferences().get(2).getPid()));

      // changing page size redoes the page numbers
      HashMap<String, String> setting = new HashMap<String, String>();
      setting.put("pageSize", "4096");
      mm.configure(setting);
      r.add(new TestResult(G, "page size 4096 -> 0x10A0 is page 1", "1", "" + mm.getReferences().get(1).getPageNumber()));

      HashMap<String, String> zero = new HashMap<String, String>();
      zero.put("frames", "0");
      r.add(new TestResult(G, "0 frames rejected", "false", "" + mm.configure(zero)));

      return r;
   }
}
