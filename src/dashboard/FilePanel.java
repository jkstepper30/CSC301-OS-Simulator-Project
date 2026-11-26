/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 File Workspace
*/
package dashboard;

import managers.FileManager;
import model.FileNode;
import engine.SimTime;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;

public class FilePanel extends JPanel {
   private Dashboard dash;
   private FileManager manager;
   private JTree tree = new JTree(new DefaultMutableTreeNode("/"));
   private JTextArea details = new JTextArea();
   private JTextField commandField = new JTextField(36);
   private JLabel queueNote = new JLabel();
   private DefaultTableModel historyModel;
   private DefaultTableModel storageModel = readOnly(new String[]{"File", "Bytes", "Share (%)"});
   private StorageChart storageChart = new StorageChart();
   private FileNode lastRoot;
   private String structure = "";
   private HashMap<String, TreePath> treePaths = new HashMap<String, TreePath>();

   private static class TreeEntry {
      String path;
      FileNode node;
      TreeEntry(String path, FileNode node){ this.path = path; this.node = node; }
      public String toString(){
         if(path.equals("/")) return "/";
         return node.getName() + (node.isDir() ? "/" : "");
      }
   }

   public FilePanel(Dashboard dash){
      this.dash = dash;
      manager = dash.getFileManager();
      setLayout(new BorderLayout());
      JTabbedPane views = new JTabbedPane();
      details.setEditable(false);
      details.setLineWrap(true);
      details.setWrapStyleWord(true);
      JScrollPane metadata = new JScrollPane(details);
      metadata.setBorder(BorderFactory.createTitledBorder("Selected node metadata and file contents"));
      JScrollPane treeScroll = new JScrollPane(tree);
      treeScroll.setMinimumSize(new Dimension(150, 80));
      metadata.setMinimumSize(new Dimension(200, 80));
      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, metadata);
      split.setDividerLocation(320);
      split.setResizeWeight(0.3);
      views.addTab("Tree and metadata", split);
      tree.addTreeSelectionListener(new TreeSelectionListener(){
         public void valueChanged(TreeSelectionEvent event){ showSelected(); }
      });
      tree.getAccessibleContext().setAccessibleName("Expandable simulated file system tree");
      historyModel = readOnly(manager.getHistoryHeaders());
      JTable historyTable = new JTable(historyModel);
      historyTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      for(int i = 0; i < historyTable.getColumnCount(); i++) historyTable.getColumnModel().getColumn(i).setPreferredWidth(110);
      historyTable.getColumnModel().getColumn(8).setPreferredWidth(320);
      views.addTab("Operation history", new JScrollPane(historyTable));
      JPanel storage = new JPanel(new BorderLayout());
      storage.add(storageChart, BorderLayout.NORTH);
      storage.add(new JScrollPane(new JTable(storageModel)), BorderLayout.CENTER);
      views.addTab("Storage", storage);
      add(views, BorderLayout.CENTER);
      add(buildCommands(), BorderLayout.SOUTH);
      refresh();
   }

   private static DefaultTableModel readOnly(String[] headers){
      return new DefaultTableModel(headers, 0){
         public boolean isCellEditable(int row, int column){ return false; }
      };
   }

   private JPanel buildCommands(){
      JPanel panel = new JPanel(new BorderLayout());
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
      JButton queue = new JButton("Queue command");
      JButton export = new JButton("Export file results");
      ActionListener submit = new ActionListener(){
         public void actionPerformed(ActionEvent event){ queueCommand(); }
      };
      queue.addActionListener(submit);
      commandField.addActionListener(submit);
      commandField.getAccessibleContext().setAccessibleName("Simulated file command");
      commandField.setToolTipText("Example: cat /docs/notes.txt or chmod /docs/notes.txt rw-r--r--");
      export.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ exportFiles(); }
      });
      actions.add(new JLabel("Command:"));
      actions.add(commandField);
      actions.add(queue);
      actions.add(export);
      panel.add(actions, BorderLayout.NORTH);
      panel.add(queueNote, BorderLayout.SOUTH);
      return panel;
   }

   private void queueCommand(){
      if(!dash.prepareEdit() || !dash.applyRunSettings()) return;
      if(manager.queueCommand(commandField.getText())){
         commandField.setText("");
         dash.refreshAll();
         queueNote.setText("Queued as " + manager.getInteractiveUser() + ". Use the shared Run or Step control.");
      } else {
         StringBuilder text = new StringBuilder("Command rejected; the file tree is unchanged.\n");
         ArrayList<String> diagnostics = manager.validate();
         for(int i = 0; i < diagnostics.size(); i++) text.append(diagnostics.get(i)).append('\n');
         dash.error(text.toString());
         dash.refreshAll();
      }
   }

   private void exportFiles(){
      if(!dash.prepareEdit()) return;
      try {
         RunExports.writeFile(manager, "exports/file");
         dash.info("Saved the file configuration, tree, operation history, metrics and events to exports/file.");
      } catch(Exception exception){
         dash.error("File export failed: " + exception.getMessage());
      }
   }

   public void refresh(){
      ArrayList<String[]> rows = manager.getTreeRows();
      StringBuilder nextStructure = new StringBuilder();
      for(int i = 0; i < rows.size(); i++) nextStructure.append(rows.get(i)[0]).append('|').append(rows.get(i)[1]).append(';');
      if(lastRoot != manager.getRoot() || !structure.equals(nextStructure.toString())){
         rebuildTree();
         lastRoot = manager.getRoot();
         structure = nextStructure.toString();
      }
      showSelected();
      historyModel.setRowCount(0);
      ArrayList<String[]> history = manager.getHistoryRows();
      for(int i = 0; i < history.size(); i++) historyModel.addRow(history.get(i));
      updateStorage(rows);
      queueNote.setText("User " + manager.getConfigValue("user") + "; latency " + manager.getConfigValue("opLatency")
         + " ms. Script mode runs the loaded script first; process mode queues only requested operations.");
   }

   private void rebuildTree(){
      ArrayList<String> expanded = new ArrayList<String>();
      Object oldRoot = tree.getModel().getRoot();
      Enumeration<TreePath> oldPaths = tree.getExpandedDescendants(new TreePath(oldRoot));
      if(oldPaths != null){
         while(oldPaths.hasMoreElements()){
            TreeEntry entry = entryAt(oldPaths.nextElement());
            if(entry != null) expanded.add(entry.path);
         }
      }
      TreeEntry oldSelection = entryAt(tree.getSelectionPath());
      String selectedPath = oldSelection == null ? "/" : oldSelection.path;
      treePaths.clear();
      DefaultMutableTreeNode rootNode = buildNode(manager.getRoot(), "/");
      tree.setModel(new DefaultTreeModel(rootNode));
      indexPaths(rootNode, new TreePath(rootNode));
      tree.expandRow(0);
      for(int i = 0; i < expanded.size(); i++){
         TreePath path = treePaths.get(expanded.get(i));
         if(path != null) tree.expandPath(path);
      }
      TreePath selected = treePaths.get(selectedPath);
      if(selected == null) selected = treePaths.get("/");
      tree.setSelectionPath(selected);
   }

   private DefaultMutableTreeNode buildNode(FileNode node, String path){
      DefaultMutableTreeNode result = new DefaultMutableTreeNode(new TreeEntry(path, node));
      if(node.isDir()){
         for(String name : node.getChildren().keySet()){
            String childPath = path.equals("/") ? "/" + name : path + "/" + name;
            result.add(buildNode(node.getChildren().get(name), childPath));
         }
      }
      return result;
   }

   private void indexPaths(DefaultMutableTreeNode node, TreePath path){
      TreeEntry entry = (TreeEntry) node.getUserObject();
      treePaths.put(entry.path, path);
      for(int i = 0; i < node.getChildCount(); i++){
         DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
         indexPaths(child, path.pathByAddingChild(child));
      }
   }

   private TreeEntry entryAt(TreePath path){
      if(path == null) return null;
      DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
      if(node.getUserObject() instanceof TreeEntry) return (TreeEntry) node.getUserObject();
      return null;
   }

   private void showSelected(){
      if(dash.busy) return;
      TreeEntry entry = entryAt(tree.getSelectionPath());
      if(entry == null){ details.setText("Select a file or directory."); return; }
      FileNode node = entry.node;
      String text = "Path: " + entry.path + "\nType: " + (node.isDir() ? "directory" : "file")
         + "\nOwner: " + node.getOwner() + "\nPermissions: " + node.getPermissions()
         + "\nSize: " + node.getSize() + " UTF-8 bytes\nCreated: " + SimTime.format(node.getCreatedTime())
         + " ms\nModified: " + SimTime.format(node.getModifiedTime()) + " ms\n";
      if(node.isDir()) text += "\nChildren: " + node.getChildren().size();
      else text += "\nContents:\n" + node.getContent();
      details.setText(text);
      details.setCaretPosition(0);
   }

   private void updateStorage(ArrayList<String[]> rows){
      long total = 0;
      ArrayList<String> names = new ArrayList<String>();
      ArrayList<Integer> sizes = new ArrayList<Integer>();
      for(int i = 0; i < rows.size(); i++){
         if(rows.get(i)[1].equals("file")){
            int size = Integer.parseInt(rows.get(i)[4]);
            names.add(rows.get(i)[0]);
            sizes.add(size);
            total += size;
         }
      }
      storageModel.setRowCount(0);
      for(int i = 0; i < names.size(); i++){
         double share = total == 0 ? 0 : 100.0 * sizes.get(i) / total;
         storageModel.addRow(new String[]{names.get(i), "" + sizes.get(i), String.format(Locale.ROOT, "%.2f", share)});
      }
      storageChart.setValues(names, sizes, total);
   }

   private static class StorageChart extends JPanel {
      private ArrayList<String> names = new ArrayList<String>();
      private ArrayList<Integer> sizes = new ArrayList<Integer>();
      private long total;
      private Color[] colors = WorkspaceTheme.chart;

      StorageChart(){
         setPreferredSize(new Dimension(500, 105));
         setBackground(Color.WHITE);
         getAccessibleContext().setAccessibleName("Storage composition bar; the table gives every file size and percentage");
      }

      void setValues(ArrayList<String> names, ArrayList<Integer> sizes, long total){
         this.names = names;
         this.sizes = sizes;
         this.total = total;
         repaint();
      }

      public void paintComponent(Graphics graphics){
         super.paintComponent(graphics);
         WorkspaceTheme.smooth(graphics);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString("Stored file content: " + total + " UTF-8 bytes (directory metadata is excluded)", 12, 20);
         int width = Math.max(1, getWidth() - 30);
         if(total == 0){
            graphics.setColor(WorkspaceTheme.mica);
            graphics.fillRoundRect(12, 32, width, 30, 6, 6);
            graphics.setColor(WorkspaceTheme.secondary);
            graphics.drawString("No stored bytes", 20, 52);
         } else {
            long used = 0;
            for(int i = 0; i < sizes.size(); i++){
               int start = (int) (used * width / total);
               used += sizes.get(i);
               int end = (int) (used * width / total);
               graphics.setColor(colors[i % colors.length]);
               graphics.fillRoundRect(12 + start, 32, Math.max(1, end - start - 1), 30, 6, 6);
               graphics.setColor(WorkspaceTheme.text);
               String label = names.get(i);
               if(graphics.getFontMetrics().stringWidth(label) + 6 < end - start) graphics.drawString(label, 15 + start, 52);
            }
         }
         graphics.setColor(WorkspaceTheme.secondary);
         graphics.drawString("The table identifies each file and its exact share; colors are supplementary.", 12, 88);
      }
   }
}
