package dashboard;

import engine.Manager;
import engine.SimTime;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

// Explorer-style details view. Opening a row navigates to that manager.
public class OverviewPanel extends JPanel {
   final Dashboard dash;
   final JLabel scenario = new JLabel();
   final JLabel summary = new JLabel();
   final DefaultTableModel model = ResultsPanel.tableModel(
      new String[]{"Name","Status","Policy","State rows","Events"});
   final JTable table = new JTable(model);

   public OverviewPanel(Dashboard dash){
      super(new BorderLayout(0,18));
      this.dash = dash;
      setBackground(Color.WHITE);
      setBorder(new EmptyBorder(22,26,16,26));
      JPanel header = new JPanel();
      header.setOpaque(false);
      header.setLayout(new BoxLayout(header,BoxLayout.Y_AXIS));
      JLabel title = new JLabel("Overview");
      title.setFont(WorkspaceTheme.title(28f));
      title.setForeground(WorkspaceTheme.text);
      scenario.setForeground(WorkspaceTheme.secondary);
      header.add(title);
      header.add(Box.createVerticalStrut(12));
      header.add(scenario);
      add(header,BorderLayout.NORTH);
      table.setRowHeight(42);
      table.setShowGrid(false);
      table.setIntercellSpacing(new Dimension(0,0));
      table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      table.setFillsViewportHeight(true);
      table.setBackground(Color.WHITE);
      table.setSelectionBackground(WorkspaceTheme.selected);
      table.setSelectionForeground(WorkspaceTheme.text);
      table.getColumnModel().getColumn(0).setPreferredWidth(185);
      javax.swing.table.DefaultTableCellRenderer name = new javax.swing.table.DefaultTableCellRenderer();
      name.setIcon(new ExplorerPane.FolderIcon(false));
      name.setIconTextGap(12);
      table.getColumnModel().getColumn(0).setCellRenderer(name);
      table.addMouseListener(new MouseAdapter(){
         public void mouseClicked(MouseEvent e){ if(e.getClickCount()==2 && table.rowAtPoint(e.getPoint())>=0) openManager(); }
      });
      table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"open manager");
      table.getActionMap().put("open manager",new AbstractAction(){
         public void actionPerformed(ActionEvent e){ openManager(); }
      });
      JScrollPane scroll = new JScrollPane(table);
      scroll.setColumnHeaderView(table.getTableHeader());
      scroll.setBorder(BorderFactory.createMatteBorder(1,0,0,0,WorkspaceTheme.stroke));
      summary.setForeground(WorkspaceTheme.secondary);
      summary.setFont(WorkspaceTheme.font(Font.PLAIN,12f));
      add(scroll);
      add(summary,BorderLayout.SOUTH);
   }

   void openManager(){
      int row = table.getSelectedRow();
      if(row >= 0) dash.showTab(table.getValueAt(row,0).toString());
   }

   public void refresh(){
      int row = 0;
      int warnings = 0;
      StringBuilder details = new StringBuilder();
      for(Manager m : dash.getController().getManagers()){
         Object[] values = {m.getName()+" Manager",m.getStatus(),m.getConfigValue("policy"),
            m.getTableRows().size(),dash.getController().getLog().countForManager(m.getName())};
         if(row == model.getRowCount()) model.addRow(values);
         else for(int col=0;col<values.length;col++) model.setValueAt(values[col],row,col);
         for(String message : m.validate()) if(message.startsWith("ERROR")){
            warnings++;
            details.append(m.getName()).append(" — ").append(message).append(" ");
         }
         row++;
      }
      scenario.setText("Scenario   /   " + dash.getController().getScenarioName());
      summary.setText(row+" managers     ·     "+SimTime.format(dash.getController().getClock().getTime())+
         " ms elapsed     ·     "+warnings+" validation warnings");
      summary.setToolTipText(details.toString());
   }
}
