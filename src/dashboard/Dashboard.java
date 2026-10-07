package dashboard;

import engine.Manager;
import engine.SimulationController;
import managers.DeviceManager;
import managers.FileManager;
import managers.MemoryManager;
import managers.NetworkManager;
import managers.ParallelManager;
import managers.ProcessManager;
import managers.SecurityManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;

// the main window: control bar on top, tabs down the left side, status bar on the bottom
public class Dashboard extends JFrame {

   // instance variables
   SimulationController controller = new SimulationController();
   ProcessManager processManager;
   MemoryManager memoryManager;
   FileManager fileManager;
   SecurityManager securityManager;
   DeviceManager deviceManager;
   NetworkManager networkManager;
   ParallelManager parallelManager;

   JTabbedPane tabs = new JTabbedPane(JTabbedPane.LEFT);
   OverviewPanel overview;
   ArrayList<ManagerPanel> managerPanels = new ArrayList<ManagerPanel>();
   ScenarioBuilderPanel builder;
   TestingCenterPanel testing;
   ResultsPanel results;
   EventExplorerPanel explorer;

   JLabel statusLabel = new JLabel();
   JTextField seedField = new JTextField("42", 5);
   JTextField stopField = new JTextField("30", 4);
   String[] speeds = {"Slow (500 ms/tick)", "Normal (200 ms/tick)", "Fast (50 ms/tick)"};
   int[] speedDelays = {500, 200, 50};
   JComboBox<String> speedBox = new JComboBox<String>(speeds);
   Timer timer;

   public Dashboard(){
      super("OS Simulator - Milestone 1 Prototype");
      setupManagers();

      setLayout(new BorderLayout());
      add(buildControlBar(), BorderLayout.NORTH);
      add(buildTabs(), BorderLayout.CENTER);

      statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
      add(statusLabel, BorderLayout.SOUTH);

      // the timer is what makes Run animate, one controller step each time it fires
      timer = new Timer(200, e -> timerTick());
      speedBox.setSelectedIndex(1);

      setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
      setSize(1250, 780);
      setLocationRelativeTo(null);
      refreshAll();
   }

   // methods
   // order here = the order managers get stepped every tick (keeps same-time events in a fixed order)
   private void setupManagers(){
      processManager = new ProcessManager(controller.getLog(), controller.getClock());
      memoryManager = new MemoryManager(controller.getLog(), controller.getClock());
      fileManager = new FileManager(controller.getLog(), controller.getClock());
      securityManager = new SecurityManager(controller.getLog(), controller.getClock());
      deviceManager = new DeviceManager(controller.getLog(), controller.getClock());
      networkManager = new NetworkManager(controller.getLog(), controller.getClock());
      parallelManager = new ParallelManager(controller.getLog(), controller.getClock());

      controller.addManager(processManager);
      controller.addManager(memoryManager);
      controller.addManager(fileManager);
      controller.addManager(securityManager);
      controller.addManager(deviceManager);
      controller.addManager(networkManager);
      controller.addManager(parallelManager);
   }

   private JPanel buildControlBar(){
      JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
      bar.setBorder(BorderFactory.createTitledBorder("Simulation Controls"));

      JButton runButton = new JButton("Run");
      JButton pauseButton = new JButton("Pause");
      JButton stepButton = new JButton("Step");
      JButton resetButton = new JButton("Reset");
      JButton baselineButton = new JButton("Load Baseline Scenario");
      JButton exportButton = new JButton("Export Event Log");

      // alt + letter shortcuts so it works without a mouse
      runButton.setMnemonic(KeyEvent.VK_R);
      pauseButton.setMnemonic(KeyEvent.VK_P);
      stepButton.setMnemonic(KeyEvent.VK_S);
      resetButton.setMnemonic(KeyEvent.VK_E);
      baselineButton.setMnemonic(KeyEvent.VK_B);
      exportButton.setMnemonic(KeyEvent.VK_X);

      runButton.addActionListener(e -> runSim());
      pauseButton.addActionListener(e -> pauseSim());
      stepButton.addActionListener(e -> stepSim());
      resetButton.addActionListener(e -> resetSim());
      baselineButton.addActionListener(e -> loadBaseline());
      exportButton.addActionListener(e -> exportLog());

      bar.add(runButton);
      bar.add(pauseButton);
      bar.add(stepButton);
      bar.add(resetButton);
      bar.add(new JLabel("   Seed:"));
      bar.add(seedField);
      bar.add(new JLabel("Stop at (ms):"));
      bar.add(stopField);
      bar.add(new JLabel("Speed:"));
      bar.add(speedBox);
      bar.add(new JLabel("   "));
      bar.add(baselineButton);
      bar.add(exportButton);
      return bar;
   }

   private JTabbedPane buildTabs(){
      overview = new OverviewPanel(this);
      tabs.addTab("Overview", overview);

      // one workspace per manager, each with its own visual area
      addManagerTab(processManager, "data/baseline/processes_baseline.csv", new GanttPanel(processManager));
      addManagerTab(memoryManager, "data/baseline/trace_baseline.txt",
         placeholder("Frame occupancy over time, hit/fault timeline and FIFO vs LRU chart - Milestone 3"));
      addManagerTab(fileManager, "data/baseline/fs_script_baseline.txt",
         placeholder("Expandable file tree, metadata panel and operation log - Milestone 3"));
      addManagerTab(securityManager, "data/security.json",
         placeholder("Permission matrix, security event timeline and severity chart - Milestone 4"));
      addManagerTab(deviceManager, "data/devices.json",
         placeholder("Device queues, request timeline and disk head movement plot - Milestone 4"));
      addManagerTab(networkManager, "data/network.json", new TopologyPanel(networkManager));
      addManagerTab(parallelManager, "data/parallel.json",
         placeholder("Multicore gantt chart, dependency graph, speedup / efficiency plots - later milestone"));

      builder = new ScenarioBuilderPanel(this);
      testing = new TestingCenterPanel(this);
      results = new ResultsPanel(this);
      explorer = new EventExplorerPanel(this);

      tabs.addTab("Scenario Builder", builder);
      tabs.addTab("Testing Center", testing);
      tabs.addTab("Results / Compare", results);
      tabs.addTab("Event Explorer", explorer);
      return tabs;
   }

   private void addManagerTab(Manager m, String defaultFile, JPanel visual){
      ManagerPanel panel = new ManagerPanel(this, m, defaultFile, visual);
      managerPanels.add(panel);
      tabs.addTab(m.getName() + " Manager", panel);
   }

   // grey box with text for visuals that get built in later milestones
   public JPanel placeholder(String text){
      JPanel p = new JPanel(new BorderLayout());
      JLabel label = new JLabel("<html><center>Planned visual:<br>" + text + "</center></html>", SwingConstants.CENTER);
      label.setFont(label.getFont().deriveFont(Font.ITALIC));
      p.add(label, BorderLayout.CENTER);
      return p;
   }

   public SimulationController getController(){
      return controller;
   }

   public ProcessManager getProcessManager(){
      return processManager;
   }

   public MemoryManager getMemoryManager(){
      return memoryManager;
   }

   public FileManager getFileManager(){
      return fileManager;
   }

   public int getStopTime(){
      return controller.getStopTime();
   }

   public void showTab(String title){
      int index = tabs.indexOfTab(title);
      if(index != -1)
         tabs.setSelectedIndex(index);
   }

   // used by the "Run Tests" button on each manager tab
   public void runTestsFor(String group){
      showTab("Testing Center");
      testing.runGroup(group);
   }

   // reads seed + stop time out of the text boxes, false if they're not valid
   private boolean applySettings(){
      long seed;
      int stop;
      try {
         seed = Long.parseLong(seedField.getText().trim());
         stop = Integer.parseInt(stopField.getText().trim());
      } catch (NumberFormatException e){
         error("Seed and Stop at must be whole numbers.");
         return false;
      }
      if(stop < 0){
         error("Stop at can't be negative.");
         return false;
      }

      // only change the seed when the run is at the start, otherwise the run wouldnt be reproducible
      if(controller.getRunState().equals("STOPPED") && seed != controller.getSeed())
         controller.setSeed(seed);
      controller.setStopTime(stop);
      return true;
   }

   private void runSim(){
      if(!applySettings())
         return;
      if(controller.isFinished()){
         error("This run is finished. Press Reset to run again.");
         return;
      }
      controller.setRunState("RUNNING");
      timer.setDelay(speedDelays[speedBox.getSelectedIndex()]);
      timer.start();
      refreshAll();
   }

   private void timerTick(){
      controller.step();
      if(controller.isFinished())
         timer.stop();
      refreshAll();
   }

   private void pauseSim(){
      timer.stop();
      if(controller.getRunState().equals("RUNNING"))
         controller.setRunState("PAUSED");
      refreshAll();
   }

   private void stepSim(){
      timer.stop();
      if(!applySettings())
         return;
      controller.step();
      if(!controller.isFinished())
         controller.setRunState("PAUSED");
      refreshAll();
   }

   private void resetSim(){
      timer.stop();
      controller.setRunState("STOPPED");
      if(!applySettings())
         return;
      controller.reset();
      refreshAll();
   }

   // loads the 3 baseline files from data/baseline
   public void loadBaseline(){
      timer.stop();
      boolean p = processManager.load("data/baseline/processes_baseline.csv");
      boolean m = memoryManager.load("data/baseline/trace_baseline.txt");
      boolean f = fileManager.load("data/baseline/fs_script_baseline.txt");
      controller.setScenarioName("baseline");
      controller.setRunState("STOPPED");
      controller.reset();
      refreshAll();

      if(p && m && f){
         info("Baseline scenario loaded (processes, memory trace, file script).\nPress Run or Step to start the clock.");
      } else {
         error("Some baseline files did not load. Make sure you started the program from the project folder\n"
            + "(the folder that has data/ in it).");
      }
   }

   private void exportLog(){
      new File("exports").mkdirs();
      String path = "exports/event_log.csv";
      if(controller.getLog().exportCsv(path))
         info("Event log saved to " + path + " (" + controller.getLog().size() + " events)");
      else
         error("Could not save " + path);
   }

   // updates every tab, called after anything changes
   public void refreshAll(){
      statusLabel.setText("Time: " + controller.getClock().getTime() + " ms   |   Run state: " + controller.getRunState()
         + "   |   Scenario: " + controller.getScenarioName() + "   |   Seed: " + controller.getSeed()
         + "   |   Events: " + controller.getLog().size());

      overview.refresh();
      for(int i = 0; i < managerPanels.size(); i++)
         managerPanels.get(i).refresh();
      results.refresh();
      explorer.refresh();
   }

   public void info(String msg){
      JOptionPane.showMessageDialog(this, msg, "OS Simulator", JOptionPane.INFORMATION_MESSAGE);
   }

   public void error(String msg){
      JOptionPane.showMessageDialog(this, msg, "OS Simulator - Problem", JOptionPane.ERROR_MESSAGE);
   }
}
