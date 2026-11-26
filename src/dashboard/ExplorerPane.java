package dashboard;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

// Windows 11 File Explorer style workspace navigation.
// Cards stay mounted so switching folders preserves their inputs.
class ExplorerPane extends JPanel {
   final DefaultListModel<String> names = new DefaultListModel<>();
   final JList<String> rail = new JList<>(names);
   final CardLayout layout = new CardLayout();
   final JPanel pages = new JPanel(layout);
   final JLabel path = new JLabel();
   final JButton back = icon("back", "Back to the previous workspace");
   final JButton forward = icon("forward", "Forward to the next workspace");
   final JButton up = icon("up", "Up to Overview");
   final JTextField search = new JTextField(16){
      // Placeholder text, drawn only while the box is empty and not being typed in.
      protected void paintComponent(Graphics g){
         super.paintComponent(g);
         if(!getText().isEmpty() || isFocusOwner()) return;
         Graphics2D pen = WorkspaceTheme.smooth(g.create());
         pen.setColor(WorkspaceTheme.secondary);
         pen.drawString("Search " + (rail.getSelectedValue() == null ? "workspaces" : rail.getSelectedValue()),
            getInsets().left, getHeight()/2 + pen.getFontMetrics().getAscent()/2 - 2);
         pen.dispose();
      }
   };
   final ArrayList<Component> views = new ArrayList<>();
   final ArrayList<Integer> history = new ArrayList<>();
   int position = -1;
   int hover = -1;
   boolean replay;

   ExplorerPane(JPanel commands, Runnable refresh){
      super(new BorderLayout());
      setBackground(WorkspaceTheme.mica);
      JPanel top = new JPanel(new BorderLayout(10,0));
      top.setBackground(WorkspaceTheme.mica);
      top.setBorder(new EmptyBorder(8,10,8,12));
      JPanel arrows = new JPanel(new FlowLayout(FlowLayout.LEFT,2,0));
      arrows.setOpaque(false);
      arrows.add(back);
      arrows.add(forward);
      arrows.add(up);
      back.addActionListener(e -> travel(-1));
      forward.addActionListener(e -> travel(1));
      up.addActionListener(e -> rail.setSelectedIndex(0));
      top.add(arrows,BorderLayout.WEST);
      // Address bar: a home glyph followed by the breadcrumb, inside a rounded field.
      path.setOpaque(true);
      path.setBackground(Color.WHITE);
      path.setIcon(new GlyphIcon("home", WorkspaceTheme.secondary));
      path.setIconTextGap(10);
      path.setBorder(BorderFactory.createCompoundBorder(
         new WorkspaceTheme.RoundBorder(WorkspaceTheme.stroke,8,0),new EmptyBorder(6,10,6,10)));
      top.add(path);
      search.setToolTipText("Type part of a workspace name and press Enter");
      search.getAccessibleContext().setAccessibleName("Search workspaces");
      search.addActionListener(e -> find(search.getText()));
      search.addFocusListener(new FocusAdapter(){
         public void focusGained(FocusEvent e){ search.repaint(); }
         public void focusLost(FocusEvent e){ search.repaint(); }
      });
      JPanel searchBox = new JPanel(new BorderLayout(4,0));
      searchBox.setOpaque(false);
      searchBox.add(search);
      JLabel lens = new JLabel(new GlyphIcon("search", WorkspaceTheme.secondary));
      lens.setBorder(new EmptyBorder(0,0,0,4));
      searchBox.add(lens,BorderLayout.EAST);
      top.add(searchBox,BorderLayout.EAST);
      JPanel header = new JPanel(new BorderLayout());
      header.setBackground(WorkspaceTheme.mica);
      header.add(top,BorderLayout.NORTH);
      header.add(commands);
      add(header,BorderLayout.NORTH);

      rail.setBackground(WorkspaceTheme.mica);
      rail.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      rail.setFixedCellHeight(36);
      rail.setFixedCellWidth(206);
      rail.setCellRenderer((list,name,index,active,focus) -> {
         boolean over = index == hover;
         // Settings app style: rounded grey fill on hover/selection and a short accent pill on the left.
         JLabel label = new JLabel(name, new FolderIcon(index == 0), JLabel.LEADING){
            protected void paintComponent(Graphics g){
               Graphics2D pen = WorkspaceTheme.smooth(g.create());
               if(active || over){
                  pen.setColor(active ? WorkspaceTheme.subtle : new Color(238,238,238));
                  pen.fillRoundRect(4,2,getWidth()-8,getHeight()-4,8,8);
               }
               if(active){
                  pen.setColor(WorkspaceTheme.accent);
                  pen.fillRoundRect(4,getHeight()/2-8,3,16,3,3);
               }
               if(focus && list.isFocusOwner()){
                  pen.setColor(WorkspaceTheme.text);
                  pen.drawRoundRect(4,2,getWidth()-9,getHeight()-5,8,8);
               }
               pen.dispose();
               super.paintComponent(g);
            }
         };
         label.setIconTextGap(12);
         label.setForeground(WorkspaceTheme.text);
         label.setBorder(new EmptyBorder(0,18,0,8));
         return label;
      });
      rail.getAccessibleContext().setAccessibleName("Workspaces");
      rail.addMouseMotionListener(new MouseMotionAdapter(){
         public void mouseMoved(MouseEvent e){
            int index = rail.locationToIndex(e.getPoint());
            if(index != hover){ hover = index; rail.repaint(); }
         }
      });
      rail.addMouseListener(new MouseAdapter(){
         public void mouseExited(MouseEvent e){ hover = -1; rail.repaint(); }
      });
      rail.addListSelectionListener(e -> {
         int index = rail.getSelectedIndex();
         if(e.getValueIsAdjusting() || index < 0) return;
         String name = names.get(index);
         layout.show(pages,name);
         path.setText("OS Simulator   ›   " + name);
         if(!replay){
            history.subList(position+1,history.size()).clear();
            history.add(index);
            position++;
         }
         back.setEnabled(position > 0);
         forward.setEnabled(position+1 < history.size());
         up.setEnabled(index != 0);
         search.repaint();
         refresh.run();
      });
      JScrollPane side = new JScrollPane(rail);
      side.setBorder(new EmptyBorder(6,4,6,4));
      side.setBackground(WorkspaceTheme.mica);
      side.getViewport().setBackground(WorkspaceTheme.mica);
      add(side,BorderLayout.WEST);
      // Content card: white layer on mica with Explorer's rounded top-left corner.
      JPanel card = new JPanel(new BorderLayout()){
         protected void paintComponent(Graphics g){
            Graphics2D pen = WorkspaceTheme.smooth(g.create());
            pen.setColor(WorkspaceTheme.mica);
            pen.fillRect(0,0,getWidth(),getHeight());
            pen.setColor(Color.WHITE);
            pen.fillRoundRect(0,0,getWidth()+16,getHeight()+16,16,16);
            pen.setColor(WorkspaceTheme.stroke);
            pen.drawRoundRect(0,0,getWidth()+16,getHeight()+16,16,16);
            pen.dispose();
         }
      };
      card.setBorder(new EmptyBorder(5,5,0,0));
      pages.setBackground(Color.WHITE);
      card.add(pages);
      add(card);
   }

   static JButton icon(String kind, String tip){
      JButton button = CommandButtonUI.subtle(new JButton(new GlyphIcon(kind, WorkspaceTheme.text)));
      button.setDisabledIcon(new GlyphIcon(kind, WorkspaceTheme.disabled));
      button.setBorder(new EmptyBorder(7,8,7,8));
      button.setToolTipText(tip);
      button.getAccessibleContext().setAccessibleName(tip);
      return button;
   }

   void find(String text){
      String wanted = text.trim().toLowerCase();
      if(wanted.isEmpty()) return;
      for(int i = 0; i < names.size(); i++){
         if(names.get(i).toLowerCase().contains(wanted)){
            rail.setSelectedIndex(i);
            search.setText("");
            rail.requestFocusInWindow();
            return;
         }
      }
      Toolkit.getDefaultToolkit().beep();
   }

   void travel(int delta){
      position += delta;
      replay = true;
      rail.setSelectedIndex(history.get(position));
      replay = false;
   }

   // Pages that bring no border of their own get a Windows 11 page header and the same margins as the
   // manager pages. views keeps the original panel so Dashboard can still compare against it.
   void addTab(String name, Component panel){
      names.addElement(name);
      views.add(panel);
      Component page = panel;
      // Nimbus hands every panel a UIResource border, so "no border of its own" means null or one of those.
      javax.swing.border.Border own = panel instanceof JComponent ? ((JComponent)panel).getBorder() : null;
      if(panel instanceof JComponent && (own == null || own instanceof javax.swing.plaf.UIResource)){
         JLabel title = new JLabel(name);
         title.setFont(WorkspaceTheme.title(24f));
         title.setForeground(WorkspaceTheme.text);
         title.setBorder(new EmptyBorder(0,8,10,0));
         JPanel frame = new JPanel(new BorderLayout());
         frame.setBackground(Color.WHITE);
         frame.setBorder(new EmptyBorder(15,16,8,16));
         frame.add(title,BorderLayout.NORTH);
         frame.add(panel);
         page = frame;
      }
      pages.add(page,name);
   }

   Component getSelectedComponent(){
      int index = rail.getSelectedIndex();
      return index < 0 ? null : views.get(index);
   }

   // Windows 11 folder: darker back tab, lighter front flap with a soft highlight. Home is the blue house.
   static class FolderIcon implements Icon {
      final boolean home;
      FolderIcon(boolean home){ this.home = home; }
      public int getIconWidth(){ return 20; }
      public int getIconHeight(){ return 18; }
      public void paintIcon(Component c, Graphics graphics, int x, int y){
         Graphics2D g = WorkspaceTheme.smooth(graphics.create());
         g.translate(x,y);
         if(home){
            g.setColor(new Color(0,120,212));
            g.fillPolygon(new int[]{1,10,19},new int[]{9,1,9},3);
            g.fillRoundRect(4,8,12,9,3,3);
            g.setColor(new Color(80,170,240));
            g.fillPolygon(new int[]{4,10,16},new int[]{9,4,9},3);
            g.setColor(Color.WHITE);
            g.fillRoundRect(8,11,4,6,2,2);
         } else {
            g.setColor(new Color(226,160,36));
            g.fillRoundRect(1,2,8,6,3,3);
            g.fillRoundRect(1,4,18,13,3,3);
            g.setColor(new Color(255,200,61));
            g.fillRoundRect(1,7,18,10,3,3);
            g.setColor(new Color(255,222,128));
            g.fillRect(2,7,16,1);
         }
         g.dispose();
      }
   }

   // Outline glyphs in the spirit of Segoe Fluent Icons, drawn so no icon font or image files are needed.
   static class GlyphIcon implements Icon {
      final String kind;
      final Color color;
      GlyphIcon(String kind, Color color){ this.kind = kind; this.color = color; }
      public int getIconWidth(){ return 16; }
      public int getIconHeight(){ return 16; }
      public void paintIcon(Component c, Graphics graphics, int x, int y){
         Graphics2D g = WorkspaceTheme.smooth(graphics.create());
         g.translate(x,y);
         g.setColor(color);
         g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         switch(kind){
            case "back": line(g,13,8,3,8); line(g,7,4,3,8); line(g,3,8,7,12); break;
            case "forward": line(g,3,8,13,8); line(g,9,4,13,8); line(g,13,8,9,12); break;
            case "up": line(g,8,13,8,3); line(g,4,7,8,3); line(g,8,3,12,7); break;
            case "down": line(g,4,6,8,10); line(g,8,10,12,6); break;
            case "right": line(g,6,4,10,8); line(g,10,8,6,12); break;
            case "left": line(g,10,4,6,8); line(g,6,8,10,12); break;
            case "search":
               g.draw(new Ellipse2D.Double(2,2,8.5,8.5));
               line(g,9.5,9.5,14,14);
               break;
            case "home":
               g.draw(path(new double[]{2.5,7.5, 8,2.5, 13.5,7.5, 13.5,14, 2.5,14}, true));
               g.draw(path(new double[]{6.5,14, 6.5,10, 9.5,10, 9.5,14}, false));
               break;
            case "play": g.draw(path(new double[]{4,2.5, 13,8, 4,13.5}, true)); break;
            case "pause":
               g.draw(new RoundRectangle2D.Double(3.5,2.5,3,11,2,2));
               g.draw(new RoundRectangle2D.Double(9.5,2.5,3,11,2,2));
               break;
            case "step":
               g.draw(path(new double[]{3,3, 10,8, 3,13}, true));
               line(g,13,3,13,13);
               break;
            case "reset":
               g.draw(new Arc2D.Double(2.5,2.5,11,11,110,280,Arc2D.OPEN));
               line(g,2.5,2.5,6,4.3); line(g,6,4.3,5.5,0.8);
               break;
            case "file":
            case "scenario":
               g.draw(path(new double[]{3.5,1.5, 9.5,1.5, 12.5,4.5, 12.5,14.5, 3.5,14.5}, true));
               g.draw(path(new double[]{9.5,1.5, 9.5,4.5, 12.5,4.5}, false));
               if(kind.equals("scenario")){ line(g,6,8,10,8); line(g,6,11,10,11); }
               break;
            case "export":
               g.draw(path(new double[]{5,6.5, 3,6.5, 3,14, 13,14, 13,6.5, 11,6.5}, false));
               line(g,8,10,8,1.5); line(g,5,4.5,8,1.5); line(g,8,1.5,11,4.5);
               break;
            case "settings":
               g.draw(new Ellipse2D.Double(5.5,5.5,5,5));
               g.draw(new Ellipse2D.Double(2.5,2.5,11,11));
               for(int i = 0; i < 8; i++){
                  double a = i * Math.PI / 4;
                  line(g,8 + Math.cos(a)*5.5,8 + Math.sin(a)*5.5,8 + Math.cos(a)*7.3,8 + Math.sin(a)*7.3);
               }
               break;
            default: break;
         }
         g.dispose();
      }

      private static void line(Graphics2D g, double x1, double y1, double x2, double y2){
         g.draw(new Line2D.Double(x1,y1,x2,y2));
      }

      private static Path2D path(double[] points, boolean closed){
         Path2D shape = new Path2D.Double();
         shape.moveTo(points[0],points[1]);
         for(int i = 2; i < points.length; i += 2) shape.lineTo(points[i],points[i+1]);
         if(closed) shape.closePath();
         return shape;
      }
   }
}
