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
import java.util.HashMap;

public class Dashboard extends JPanel {
   SimulationController controller = new SimulationController();
   ProcessManager processManager;
   MemoryManager memoryManager;
   FileManager fileManager;
   ExplorerPane tabs;
   JPanel commands;
   OverviewPanel overview;
   ArrayList<ManagerPanel> managerPanels = new ArrayList<ManagerPanel>();
   ScenarioBuilderPanel builder;
   TestingCenterPanel testing;
   ResultsPanel results;
   EventExplorerPanel explorer;
   JLabel statusLabel = new JLabel();
   JTextField seedField = new JTextField("42", 8);
   JTextField stopField = new JTextField("1000", 6);
   String[] speeds = {"Slow", "Normal", "Fast"};
   int[] speedDelays = {500, 200, 25};
   JComboBox<String> speedBox = new JComboBox<String>(speeds);
   Timer timer;
   boolean busy = false;
   boolean pauseRequested = false;

   public Dashboard(){

      setupManagers();
      controller.setStopTime(SimTime.parseMillis(stopField.getText()));
      setLayout(new BorderLayout());

      add(buildTabs(), BorderLayout.CENTER);
      // Explorer status bar: small secondary text on the mica background.
      setBackground(WorkspaceTheme.mica);
      statusLabel.setOpaque(true);
      statusLabel.setBackground(WorkspaceTheme.mica);
      statusLabel.setForeground(WorkspaceTheme.secondary);
      statusLabel.setFont(WorkspaceTheme.font(java.awt.Font.PLAIN, 12f));
      statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 16, 6, 16));
      add(statusLabel, BorderLayout.SOUTH);
      timer = new Timer(200, new ActionListener(){
         public void actionPerformed(ActionEvent event){
            advance(false);
         }
      });
      speedBox.setSelectedIndex(1);

      refreshAll();
   }

   private void setupManagers(){
      controller = engine.ScenarioFile.newController();
      bindManagers();
   }

   private void bindManagers(){
      processManager = (ProcessManager) controller.getManager("Process");
      memoryManager = (MemoryManager) controller.getManager("Memory");
      fileManager = (FileManager) controller.getManager("File");
   }

   public void installScenario(SimulationController next){
      timer.stop();
      remove(tabs);
      controller = next;
      bindManagers();
      seedField.setText("" + next.getSeed());
      stopField.setText(SimTime.format(next.getStopTime()));
      managerPanels.clear();

      add(buildTabs(), BorderLayout.CENTER);
      builder.copyFromManager();
      revalidate();
      repaint();
      refreshAll();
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
            if(command.equals("m3")) loadM3Demo();
            if(command.equals("m4") && prepareEdit()){
               try { installScenario(MilestoneDemo.scenario()); showTab("Process Manager"); }
               catch(Exception exception){ error(exception.getMessage()); }
            }
            if(command.equals("export")) exportRun();
         }
      });
      return button;
   }

   // Windows 11 Explorer command bar: one accent action, then subtle icon buttons split into groups.
   private JPanel buildControlBar(){
      JPanel bar = new JPanel(new java.awt.BorderLayout());
      bar.setBackground(WorkspaceTheme.mica);
      bar.setBorder(BorderFactory.createEmptyBorder(0,8,6,8));
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));
      actions.setOpaque(false);
      JButton run = CommandButtonUI.accent(button("Run", KeyEvent.VK_R, "run"));
      run.setIcon(new ExplorerPane.GlyphIcon("play", java.awt.Color.WHITE));
      actions.add(run);
      actions.add(divider());
      actions.add(command(button("Pause", KeyEvent.VK_P, "pause"), "pause"));
      actions.add(command(button("Step", KeyEvent.VK_S, "step"), "step"));
      actions.add(command(button("Reset", KeyEvent.VK_E, "reset"), "reset"));
      actions.add(divider());
      // Dropdown button: label first, chevron after it, like Explorer's Sort and View menus.
      JButton load = command(new JButton("Load scenario"), "down");
      load.setHorizontalTextPosition(SwingConstants.LEADING);
      javax.swing.JPopupMenu scenarios = new javax.swing.JPopupMenu();
      scenarios.setBorder(BorderFactory.createEmptyBorder(4,0,4,0));
      for(String[] item : new String[][]{{"Load Baseline","baseline"},{"Load M3 Integration","m3"},{"Load M4 Integration","m4"}}){
         JButton action = button(item[0],0,item[1]);
         javax.swing.JMenuItem entry = scenarios.add(item[0]);
         entry.setBorder(BorderFactory.createEmptyBorder(7,14,7,24));
         entry.addActionListener(e -> action.doClick());
      }
      load.addActionListener(e -> scenarios.show(load,0,load.getHeight()+2));
      actions.add(load);
      actions.add(command(button("Export run", KeyEvent.VK_X, "export"), "export"));
      actions.add(divider());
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

      seedField.getAccessibleContext().setAccessibleName("Simulation seed");
      stopField.getAccessibleContext().setAccessibleName("Stop time in milliseconds");
      JButton options = command(new JButton("Run settings"), "settings");
      options.addActionListener(e -> JOptionPane.showMessageDialog(this,settings,"Run settings",JOptionPane.PLAIN_MESSAGE));
      actions.add(options);
      bar.add(actions);
      return bar;
   }

   private JButton command(JButton button, String glyph){
      CommandButtonUI.subtle(button);
      button.setIcon(new ExplorerPane.GlyphIcon(glyph, WorkspaceTheme.text));
      button.setBorder(BorderFactory.createEmptyBorder(7,10,7,10));
      return button;
   }

   // Thin vertical rule between command groups, like the separators in Explorer's command bar.
   private JPanel divider(){
      JPanel line = new JPanel();
      line.setBackground(WorkspaceTheme.strokeStrong);
      line.setPreferredSize(new java.awt.Dimension(1,20));
      JPanel gap = new JPanel(new FlowLayout(FlowLayout.CENTER,6,6));
      gap.setOpaque(false);
      gap.add(line);
      return gap;
   }

   private ExplorerPane buildTabs(){
      if(commands == null) commands = buildControlBar();
      tabs = new ExplorerPane(commands, this::refreshAll);
      overview = new OverviewPanel(this);
      tabs.addTab("Overview", overview);
      addManagerTab(processManager, "data/baseline/processes_baseline.csv", new GanttPanel(processManager));
      addManagerTab(memoryManager, "data/m3/trace.txt", new MemoryPanel(this));
      addManagerTab(fileManager, "data/m3/fs_script.txt", new FilePanel(this));
      addManagerTab(controller.getManager("Security"), "data/m4/security.json", new SecurityPanel(this, (SecurityManager) controller.getManager("Security")));
      addManagerTab(controller.getManager("Device"), "data/m4/devices.json", new DeviceTimelinePanel((DeviceManager) controller.getManager("Device")));
      addManagerTab(controller.getManager("Network"), "data/m4/network.json", new TopologyPanel((NetworkManager) controller.getManager("Network")));
      addManagerTab(controller.getManager("Parallel"), "data/m4/parallel_tasks.csv", new ParallelPanel(this, (ParallelManager) controller.getManager("Parallel")));
      builder = new ScenarioBuilderPanel(this);
      testing = new TestingCenterPanel(this);
      results = new ResultsPanel(this);
      explorer = new EventExplorerPanel(this);
      tabs.addTab("Scenario Builder", builder);
      tabs.addTab("Testing Center", testing);
      tabs.addTab("Results / Compare", results);
      tabs.addTab("Event Explorer", explorer);
      tabs.rail.setSelectedIndex(0);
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
      int index = tabs.names.indexOf(title);
      if(index >= 0) tabs.rail.setSelectedIndex(index);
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
      if(!hasInput()){
         error("Load a manager input or a scenario first.");
         return;
      }
      if(!processManager.integrationProblem().isEmpty()){
         error(processManager.integrationProblem());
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
      if(!hasInput()){
         error("Load a manager input or a scenario first.");
         return;
      }
      if(!processManager.integrationProblem().isEmpty()){
         error(processManager.integrationProblem());
         return;
      }
      advance(true);
   }

   private boolean hasInput(){
      for(Manager manager : controller.getManagers())
         if(((engine.BaseManager) manager).isLoaded()) return true;
      return fileManager.hasPendingRequests();
   }

   public void resetSim(){
      if(!prepareEdit() || !applyRunSettings()) return;
      controller.reset();
      results.clearComparison();
      refreshAll();
   }

   public void loadBaseline(){
      if(!prepareEdit()) return;
      installScenario(engine.ScenarioFile.newController());
      processManager.clearRequests();
      HashMap<String, String> mode = new HashMap<String, String>();
      mode.put("mode", "trace");
      memoryManager.configure(mode);
      mode.put("mode", "script");
      fileManager.configure(mode);
      boolean processLoaded = processManager.load("data/baseline/processes_baseline.csv");
      boolean memoryLoaded = memoryManager.load("data/baseline/trace_baseline.txt");
      boolean fileLoaded = fileManager.load("data/baseline/fs_script_baseline.txt");
      scenarioChanged("baseline");
      if(processLoaded && memoryLoaded && fileLoaded){
         builder.copyFromManager();
         stopField.setText("100");
         for(int i = 0; i < managerPanels.size(); i++) managerPanels.get(i).syncSettings();
         info("Baseline loaded. Process, Memory and File execute on the shared clock. Stop time set to 100 ms.");
      } else {
         error("Some baseline files could not load. Start from the project folder containing data/.");
      }
   }

   public void loadM3Demo(){
      if(!prepareEdit()) return;
      installScenario(engine.ScenarioFile.newController());
      HashMap<String, String> settings = new HashMap<String, String>();
      settings.put("policy", "FCFS");
      settings.put("contextSwitch", "0");
      processManager.configure(settings);
      settings.clear();
      settings.put("policy", "FIFO");
      settings.put("mode", "process");
      settings.put("pageSize", "256");
      settings.put("frames", "3");
      settings.put("faultLatency", "2");
      settings.put("accessLatency", "0.1");
      boolean memoryReady = memoryManager.configure(settings);
      settings.clear();
      settings.put("mode", "process");
      settings.put("user", "student");
      settings.put("opLatency", "1");
      boolean fileReady = fileManager.configure(settings);
      boolean processReady = processManager.load("data/m3/processes.csv");
      boolean requestsReady = processManager.loadRequests("data/m3/process_requests.txt");
      if(memoryReady && fileReady && processReady && requestsReady){
         stopField.setText("100");
         seedField.setText("42");
         scenarioChanged("M3 integrated memory and authorized files");
         builder.copyFromManager();
         for(int i = 0; i < managerPanels.size(); i++) managerPanels.get(i).syncSettings();
         showTab("Process Manager");
         info("M3 scenario loaded. Run it, then inspect process blocks, Memory history and File permissions.\nP1 is student; P2 is guest. The guest write must be denied.");
      } else {
         error("M3 input failed: " + processManager.validate() + memoryManager.validate() + fileManager.validate());
      }
   }

   private void exportRun(){
      if(!prepareEdit()) return;
      try {
         RunExports.writeRun(processManager, controller, "exports/current");
         info("Saved the run summary, CPU Gantt image, manager tables and event log to exports/current.\nTo reload process inputs, copy them into data/scenarios first.");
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
