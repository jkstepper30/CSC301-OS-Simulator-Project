/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Security Session, Permissions and Audit Workspace
*/
package dashboard;

import managers.SecurityManager;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

public class SecurityPanel extends JPanel {
   private Dashboard dash;
   private SecurityManager manager;
   private JComboBox<String> users = new JComboBox<String>();
   private JComboBox<String> roles = new JComboBox<String>();
   private JComboBox<String> actions;
   private JPasswordField password = new JPasswordField(10);
   private JTextField resource = new JTextField("/notes", 9);
   private JLabel session = new JLabel();
   private JLabel message = new JLabel("Load a policy to select a demo account.");
   private String[] severities = {"INFO", "WARNING", "HIGH"};
   private JComboBox<String> severity = new JComboBox<String>(new String[]{"All", "INFO", "WARNING", "HIGH"});
   private JTextField filter = new JTextField(12);
   private DefaultTableModel audit;
   private SecurityChart timeline;
   private SecurityChart counts;

   public SecurityPanel(Dashboard dash, SecurityManager manager){
      super(new BorderLayout());
      this.dash = dash;
      this.manager = manager;
      actions = new JComboBox<String>(manager.getActions());
      audit = ResultsPanel.tableModel(manager.getAuditHeaders());
      JTabbedPane views = new JTabbedPane();
      views.addTab("Sessions and policy", controls());
      JPanel auditView = new JPanel(new BorderLayout());
      JPanel filters = row();
      filters.add(new JLabel("Severity"));
      filters.add(severity);
      filters.add(new JLabel("Contains"));
      filters.add(filter);
      filters.add(button("Filter"));
      filters.add(button("Export audit CSV"));
      auditView.add(filters, BorderLayout.NORTH);
      auditView.add(new JScrollPane(new JTable(audit)), BorderLayout.CENTER);
      views.addTab("Audit log", auditView);
      timeline = new SecurityChart(true);
      counts = new SecurityChart(false);
      views.addTab("Event timeline", new JScrollPane(timeline));
      views.addTab("Severity counts", new JScrollPane(counts));
      add(views, BorderLayout.CENTER);
      add(message, BorderLayout.SOUTH);
      refresh();
   }

   private JPanel row(){ return new JPanel(new FlowLayout(FlowLayout.LEFT)); }

   private JPanel controls(){
      JPanel panel = new JPanel();
      panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
      JPanel login = row();
      login.add(new JLabel("Demo account"));
      login.add(users);
      login.add(new JLabel("Demo password"));
      login.add(password);
      login.add(button("Login"));
      login.add(button("Logout"));
      login.add(session);
      panel.add(login);
      JPanel request = row();
      request.add(new JLabel("Permission"));
      request.add(actions);
      request.add(new JLabel("Resource"));
      request.add(resource);
      request.add(button("Check session"));
      panel.add(request);
      JPanel policy = row();
      policy.add(new JLabel("Role"));
      policy.add(roles);
      policy.add(button("Grant"));
      policy.add(button("Revoke"));
      panel.add(policy);
      return panel;
   }

   private JButton button(final String title){
      JButton button = new JButton(title);
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ perform(title); }
      });
      return button;
   }

   private void perform(String title){
      if(title.equals("Filter")){ refresh(); return; }
      if(!dash.prepareEdit()) return;
      if(!manager.isLoaded()){
         message.setText("Load data/m4/security.json first.");
         return;
      }
      String action = (String) actions.getSelectedItem();
      if(title.equals("Login")){
         boolean ok = manager.login((String) users.getSelectedItem(), new String(password.getPassword()));
         password.setText("");
         message.setText(ok ? "Demo login accepted." : "Demo login failed.");
      } else if(title.equals("Logout")){
         manager.logout();
         message.setText("Signed out.");
      } else if(title.equals("Grant") || title.equals("Revoke")){
         boolean ok = manager.changePermission((String) roles.getSelectedItem(), action, title.equals("Grant"));
         message.setText(ok ? "Role permissions updated." : "Policy change denied.");
      } else if(title.equals("Check session")){
         boolean ok = manager.checkSession(action, resource.getText().trim());
         message.setText(ok ? "Role allows this request." : "Role denies this request.");
      } else if(title.equals("Export audit CSV")){
         try {
            Files.createDirectories(Path.of("exports"));
            RunExports.writeTable("exports/security_audit.csv", manager.getAuditHeaders(), manager.getAuditRows());
            message.setText("Saved exports/security_audit.csv.");
         } catch(Exception exception){ dash.error(exception.getMessage()); }
      }
      dash.refreshAll();
   }

   private void choices(JComboBox<String> box, String[] values){
      boolean same = values.length == box.getItemCount();
      for(int i = 0; same && i < values.length; i++) same = values[i].equals(box.getItemAt(i));
      if(same) return;
      box.removeAllItems();
      for(int i = 0; i < values.length; i++) box.addItem(values[i]);
   }

   public void refresh(){
      choices(users, manager.getUsers());
      choices(roles, manager.getRoles());
      session.setText(manager.getSession().isEmpty() ? "Signed out" : "Signed in as " + manager.getSession());
      ArrayList<String[]> rows = manager.getAuditRows();
      ArrayList<String[]> selected = new ArrayList<String[]>();
      String term = filter.getText().strip().toLowerCase(Locale.ROOT);
      for(int i = 0; i < rows.size(); i++){
         String[] row = rows.get(i);
         if(severity.getSelectedIndex() != 0 && !row[2].equals(severity.getSelectedItem())) continue;
         if(String.join(" ", row).toLowerCase(Locale.ROOT).contains(term)) selected.add(row);
      }
      ResultsPanel.fill(audit, selected);
      timeline.setPreferredSize(new Dimension(720, Math.max(90, 30 + rows.size() * 22)));
      timeline.revalidate();
      timeline.repaint();
      counts.repaint();
   }

   private class SecurityChart extends JPanel {
      private boolean showTimeline;
      // Windows 11 informational, caution and critical colors.
      private Color[] colors = {new Color(0, 95, 184), new Color(157, 93, 0), new Color(196, 43, 28)};

      SecurityChart(boolean showTimeline){
         this.showTimeline = showTimeline;
         setBackground(Color.WHITE);
         setPreferredSize(new Dimension(500, 140));
      }

      protected void paintComponent(Graphics graphics){
         super.paintComponent(graphics);
         WorkspaceTheme.smooth(graphics);
         graphics.setColor(WorkspaceTheme.text);
         if(showTimeline){
            ArrayList<String[]> rows = manager.getAuditRows();
            if(rows.isEmpty()) graphics.drawString("Run a workload or try a demo login to record events.", 12, 24);
            for(int i = 0; i < rows.size(); i++){
               String[] row = rows.get(i);
               int y = 22 + i * 22;
               int index = row[2].equals("HIGH") ? 2 : (row[2].equals("WARNING") ? 1 : 0);
               graphics.setColor(colors[index]);
               graphics.fillOval(12, y - 8, 8, 8);
               graphics.setColor(WorkspaceTheme.text);
               graphics.drawString("#" + row[0] + "   " + row[1] + " ms   " + row[2] + "   " + row[4]
                  + "   " + row[5] + "   " + row[6] + "   " + row[7], 29, y);
            }
         } else {
            HashMap<String, String> metrics = manager.metrics();
            int maximum = 1;
            for(int i = 0; i < severities.length; i++)
               maximum = Math.max(maximum, Integer.parseInt(metrics.get(severities[i])));
            for(int i = 0; i < severities.length; i++){
               int number = Integer.parseInt(metrics.get(severities[i]));
               int y = 28 + i * 30;
               graphics.setColor(WorkspaceTheme.text);
               graphics.drawString(severities[i] + "  " + number, 8, y);
               graphics.setColor(colors[i]);
               graphics.fillRoundRect(110, y - 13, (getWidth() - 130) * number / maximum, 15, 4, 4);
            }
         }
      }
   }
}
