/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Shared simulation controls
 */
package dashboard;

import engine.Manager;
import engine.SimTime;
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
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.util.ArrayList;

public class Dashboard extends JFrame {
   SimulationController controller = new SimulationController();
   ProcessManager processManager;
   MemoryManager memoryManager;
   FileManager fileManager;
   JTabbedPane tabs = new JTabbedPane(JTabbedPane.LEFT);
   OverviewPanel overview;
   ArrayList<ManagerPanel> managerPanels = new ArrayList<ManagerPanel>();
   ScenarioBuilderPanel builder;
   TestingCenterPanel testing;
   ResultsPanel results;
   EventExplorerPanel explorer;
   JLabel statusLabel = new JLabel();
   JTextField seedField = new JTextField("42", 8);
   JTextField stopField = new JTextField("30", 6);
   String[] speeds = {"Slow", "Normal", "Fast"};
   int[] speedDelays = {500, 200, 25};
   JComboBox<String> speedBox = new JComboBox<String>(speeds);
   Timer timer;
   boolean busy = false;
   boolean pauseRequested = false;

   public Dashboard(){
      super("OS Simulator - Milestone 2 CPU Scheduling");
      setupManagers();
      setLayout(new BorderLayout());
      add(buildControlBar(), BorderLayout.NORTH);
      add(buildTabs(), BorderLayout.CENTER);
      statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
      add(statusLabel, BorderLayout.SOUTH);
      timer = new Timer(200, new ActionListener(){
         public void actionPerformed(ActionEvent event){
            advance(false);
         }
      });
      speedBox.setSelectedIndex(1);
      setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
      setSize(1360, 880);
      setLocationRelativeTo(null);
      refreshAll();
   }

   private void setupManagers(){
      processManager = new ProcessManager(controller.getLog(), controller.getClock());
      memoryManager = new MemoryManager(controller.getLog(), controller.getClock());
      fileManager = new FileManager(controller.getLog(), controller.getClock());
      controller.addManager(processManager);
      controller.addManager(memoryManager);
      controller.addManager(fileManager);
      controller.addManager(new SecurityManager(controller.getLog(), controller.getClock()));
      controller.addManager(new DeviceManager(controller.getLog(), controller.getClock()));
      controller.addManager(new NetworkManager(controller.getLog(), controller.getClock()));
      controller.addManager(new ParallelManager(controller.getLog(), controller.getClock()));
   }

   private JButton button(String title, int key, final String command){
      JButton button = new JButton(title);
      button.setMnemonic(key);
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(command.equals("run")) runSim();
            if(command.equals("pause")) pauseSim();
            if(command.equals("step")) stepSim();
            if(command.equals("reset")) resetSim();
            if(command.equals("baseline")) loadBaseline();
            if(command.equals("export")) exportRun();
         }
      });
      return button;
   }

   private JPanel buildControlBar(){
      JPanel bar = new JPanel(new GridLayout(2, 1));
      bar.setBorder(BorderFactory.createTitledBorder("Shared simulation controls"));
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
      actions.add(button("Run", KeyEvent.VK_R, "run"));
      actions.add(button("Pause", KeyEvent.VK_P, "pause"));
      actions.add(button("Step", KeyEvent.VK_S, "step"));
      actions.add(button("Reset", KeyEvent.VK_E, "reset"));
      actions.add(button("Load Baseline Scenario", KeyEvent.VK_B, "baseline"));
      actions.add(button("Export Run", KeyEvent.VK_X, "export"));
      JPanel settings = new JPanel(new FlowLayout(FlowLayout.LEFT));
      settings.add(new JLabel("Seed:"));
      settings.add(seedField);
      settings.add(new JLabel("Stop at (ms):"));
      settings.add(stopField);
      settings.add(new JLabel("Animation speed:"));
      settings.add(speedBox);
      speedBox.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(timer != null) timer.setDelay(speedDelays[speedBox.getSelectedIndex()]);
         }
      });
      settings.add(new JLabel("Step settles the next event time. Input/settings changes reset the run."));
      seedField.getAccessibleContext().setAccessibleName("Simulation seed");
      stopField.getAccessibleContext().setAccessibleName("Stop time in milliseconds");
      bar.add(actions);
      bar.add(settings);
      return bar;
   }

   private JTabbedPane buildTabs(){
      overview = new OverviewPanel(this);
      tabs.addTab("Overview", overview);
      addManagerTab(processManager, "data/baseline/processes_baseline.csv", new GanttPanel(processManager));
      addManagerTab(memoryManager, "data/baseline/trace_baseline.txt", placeholder("Memory parsing only; replacement algorithms are planned for M3."));
      addManagerTab(fileManager, "data/baseline/fs_script_baseline.txt", placeholder("File script parsing only; execution is planned for M3."));
      addManagerTab(controller.getManager("Security"), "data/security.json", placeholder("Security demo only; authorization is planned for M4."));
      addManagerTab(controller.getManager("Device"), "data/devices.json", placeholder("Device demo only; device scheduling is planned for M4."));
      addManagerTab(controller.getManager("Network"), "data/network.json", new TopologyPanel((NetworkManager) controller.getManager("Network")));
      addManagerTab(controller.getManager("Parallel"), "data/parallel.json", placeholder("Parallel demo only; multicore execution is planned for a later milestone."));
      builder = new ScenarioBuilderPanel(this);
      testing = new TestingCenterPanel(this);
      results = new ResultsPanel(this);
      explorer = new EventExplorerPanel(this);
      tabs.addTab("Scenario Builder", builder);
      tabs.addTab("Testing Center", testing);
      tabs.addTab("Results / Compare", results);
      tabs.addTab("Event Explorer", explorer);
      tabs.addChangeListener(new ChangeListener(){
         public void stateChanged(ChangeEvent event){ refreshAll(); }
      });
      return tabs;
   }

   private void addManagerTab(Manager manager, String path, JPanel visual){
      ManagerPanel panel = new ManagerPanel(this, manager, path, visual);
      managerPanels.add(panel);
      tabs.addTab(manager.getName() + " Manager", panel);
   }

   public JPanel placeholder(String text){
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(new JLabel("<html><center>" + text + "</center></html>", SwingConstants.CENTER), BorderLayout.CENTER);
      return panel;
   }

   public SimulationController getController(){ return controller; }
   public ProcessManager getProcessManager(){ return processManager; }
   public MemoryManager getMemoryManager(){ return memoryManager; }
   public FileManager getFileManager(){ return fileManager; }
   public int getStopTime(){ return controller.getStopTime(); }

   public void showTab(String title){
      int index = tabs.indexOfTab(title);
      if(index >= 0) tabs.setSelectedIndex(index);
   }

   public void runTestsFor(String group){
      showTab("Testing Center");
      testing.runGroup(group);
   }

   // Workers own the live model until their done method runs.
   public boolean prepareEdit(){
      timer.stop();
      pauseRequested = true;
      if(busy){
         error("An operation is finishing. Try again when the status is ready.");
         return false;
      }
      if(controller.getRunState().equals("RUNNING")) controller.setRunState("PAUSED");
      return true;
   }

   public boolean beginWork(String message){
      if(!prepareEdit()) return false;
      busy = true;
      statusLabel.setText(message);
      return true;
   }

   public void endWork(){
      busy = false;
      refreshAll();
   }

   public void scenarioChanged(String name){
      controller.setScenarioName(name);
      controller.reset();
      results.clearComparison();
      refreshAll();
   }

   public boolean applyRunSettings(){
      long seed;
      int stop;
      try {
         seed = Long.parseLong(seedField.getText().trim());
         stop = SimTime.parseMillis(stopField.getText().trim());
         if(stop < 0) throw new IllegalArgumentException("Stop time cannot be negative.");
      } catch(IllegalArgumentException exception){
         error("Use a whole-number seed and nonnegative stop time in exact 0.1 ms units.\n" + exception.getMessage());
         return false;
      }
      if(seed != controller.getSeed() || stop != controller.getStopTime()){
         controller.reset();
         controller.setSeed(seed);
         controller.setStopTime(stop);
         results.clearComparison();
      }
      return true;
   }

   public void runSim(){
      if(!prepareEdit() || !applyRunSettings()) return;
      if(processManager.getProcesses().size() == 0){
         error("Load a process scenario first.");
         return;
      }
      if(controller.isFinished()){
         error("This run is finished. Reset to replay it.");
         return;
      }
      pauseRequested = false;
      controller.setRunState("RUNNING");
      timer.setDelay(speedDelays[speedBox.getSelectedIndex()]);
      timer.start();
      refreshAll();
   }

   private void advance(final boolean singleStep){
      if(!singleStep && !timer.isRunning()) return;
      if(busy || controller.isFinished()) return;
      busy = true;
      statusLabel.setText("Settling the next event time...");
      SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>(){
         protected Void doInBackground(){
            controller.step();
            return null;
         }
         protected void done(){
            try {
               get();
            } catch(Exception exception){
               timer.stop();
               controller.setRunState("PAUSED");
               error("Simulation stopped: " + exception.getMessage());
            }
            busy = false;
            if(controller.isFinished()) timer.stop();
            else if(singleStep || pauseRequested) controller.setRunState("PAUSED");
            refreshAll();
         }
      };
      worker.execute();
   }

   private void pauseSim(){
      timer.stop();
      pauseRequested = true;
      if(!busy){
         if(!controller.isFinished()) controller.setRunState("PAUSED");
         refreshAll();
      } else {
         statusLabel.setText("Pausing after the current event time...");
      }
   }

   private void stepSim(){
      if(!prepareEdit() || !applyRunSettings()) return;
      if(processManager.getProcesses().size() == 0){
         error("Load a process scenario first.");
         return;
      }
      advance(true);
   }

   public void resetSim(){
      if(!prepareEdit() || !applyRunSettings()) return;
      controller.reset();
      results.clearComparison();
      refreshAll();
   }

   public void loadBaseline(){
      if(!prepareEdit()) return;
      boolean processLoaded = processManager.load("data/baseline/processes_baseline.csv");
      boolean memoryLoaded = memoryManager.load("data/baseline/trace_baseline.txt");
      boolean fileLoaded = fileManager.load("data/baseline/fs_script_baseline.txt");
      scenarioChanged("baseline");
      if(processLoaded && memoryLoaded && fileLoaded){
         builder.copyFromManager();
         info("Baseline loaded. Process scheduling runs in M2; memory and file workspaces remain parsers.");
      } else {
         error("Some baseline files could not load. Start from the project folder containing data/.");
      }
   }

   private void exportRun(){
      if(!prepareEdit()) return;
      try {
         RunExports.writeRun(processManager, controller, "exports/current");
         info("Saved configuration, input, events, results, metrics, Gantt intervals and states to exports/current.\nTo reload processes.csv, copy it into data/scenarios first.");
      } catch(Exception exception){
         error("Export failed: " + exception.getMessage());
      }
   }

   public void refreshAll(){
      if(busy) return;
      statusLabel.setText("Time: " + SimTime.format(controller.getClock().getTime()) + " ms | " + controller.getRunState()
         + " | Scenario: " + controller.getScenarioName() + " | Seed: " + controller.getSeed()
         + " | Events: " + controller.getLog().size());
      overview.refresh();
      for(int i = 0; i < managerPanels.size(); i++){
         if(tabs.getSelectedComponent() == managerPanels.get(i)) managerPanels.get(i).refresh();
      }
      if(tabs.getSelectedComponent() == results) results.refresh();
      if(tabs.getSelectedComponent() == explorer) explorer.refresh();
   }

   public void info(String text){
      JOptionPane.showMessageDialog(this, text, "OS Simulator", JOptionPane.INFORMATION_MESSAGE);
   }

   public void error(String text){
      JOptionPane.showMessageDialog(this, text, "OS Simulator - Problem", JOptionPane.ERROR_MESSAGE);
   }
}
