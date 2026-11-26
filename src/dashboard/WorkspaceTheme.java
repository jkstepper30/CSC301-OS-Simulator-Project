package dashboard;

import java.awt.*;
import java.util.ArrayList;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;

// Shared Windows 11 (Fluent, light mode) palette and the painters that flatten Nimbus to match it.
public class WorkspaceTheme  {
   // mica is the window chrome behind the nav rail, address bar and status bar. Content sits on white.
   static final Color mica = new Color(243, 243, 243);
   static final Color surface = new Color(249, 249, 249);
   static final Color accent = new Color(0, 95, 184);
   static final Color accentHover = new Color(25, 110, 191);
   static final Color accentPressed = new Color(51, 128, 198);
   // Explorer's light blue row selection and the softer blue used on hover.
   static final Color selected = new Color(204, 232, 255);
   static final Color hover = new Color(229, 243, 255);
   // Subtle fills used by the nav rail and the command bar (Settings app style).
   static final Color subtle = new Color(234, 234, 234);
   static final Color subtlePressed = new Color(237, 237, 237);
   static final Color stroke = new Color(229, 229, 229);
   static final Color strokeStrong = new Color(204, 204, 204);
   static final Color fieldLine = new Color(134, 134, 134);
   static final Color text = new Color(26, 26, 26);
   static final Color secondary = new Color(96, 96, 96);
   static final Color disabled = new Color(160, 160, 160);
   // Windows 11 chart tints. Dark text stays readable on every one of them.
   static final Color[] chart = {
      new Color(173, 214, 255), new Color(255, 205, 168), new Color(178, 222, 178),
      new Color(214, 199, 238), new Color(247, 186, 194), new Color(168, 228, 232)
   };
   static String family = "SansSerif";

   static void install(){
      try {
         UIManager.setLookAndFeel(new NimbusLookAndFeel());
         // Static Segoe UI renders reliably in Java; the newer variable version does not.
         if(!new Font("Segoe UI", Font.PLAIN, 13).getFamily().equals("Dialog")) family = "Segoe UI";
         // Nimbus derives every component font from its own defaultFont entry, so set it in both tables.
         UIManager.put("defaultFont", font(Font.PLAIN, 13));
         style("defaultFont", font(Font.PLAIN, 13));
         UIManager.put("ButtonUI", "dashboard.CommandButtonUI");
         UIManager.put("ScrollBarUI", "dashboard.WorkspaceTheme$ThinScrollBarUI");
         style("Table.rowHeight", 30);
         UIManager.put("control", Color.WHITE);
         UIManager.put("nimbusBase", new Color(118, 118, 118));
         UIManager.put("nimbusBlueGrey", new Color(214, 214, 214));
         UIManager.put("nimbusBorder", stroke);
         UIManager.put("nimbusFocus", accent);
         UIManager.put("nimbusSelectionBackground", accent);
         UIManager.put("nimbusLightBackground", Color.WHITE);
         UIManager.put("nimbusDisabledText", disabled);
         UIManager.put("text", text);
         style("Button.disabledText", disabled);
         style("Table.alternateRowColor", Color.WHITE);
         style("Table.showGrid", false);
         style("Table[Enabled+Selected].textBackground", selected);
         style("Table[Enabled+Selected].textForeground", text);
         style("Table.scrollPaneCornerComponent", (UIDefaults.ActiveValue) table -> {
            JPanel corner = new JPanel();
            corner.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, stroke));
            return corner;
         });
         style("List[Selected].textBackground", selected);
         style("List[Selected].textForeground", text);
         style("List:\"List.cellRenderer\"[Selected].background", selected);
         style("List:\"List.cellRenderer\"[Selected].textForeground", text);
         style("ComboBox:\"ComboBox.listRenderer\"[Selected].background", hover);
         style("ComboBox:\"ComboBox.listRenderer\"[Selected].textForeground", text);
         style("Tree:TreeCell[Enabled+Selected].textForeground", text);
         style("Tree:TreeCell[Focused+Selected].textForeground", text);
         style("MenuItem[MouseOver].textForeground", text);
         style("Menu[Enabled+Selected].textForeground", text);
         style("Tree.closedIcon", new ExplorerPane.FolderIcon(false));
         style("Tree.openIcon", new ExplorerPane.FolderIcon(false));
         style("Tree.leafIcon", new ExplorerPane.GlyphIcon("file", secondary));
         style("Tree.collapsedIcon", new ExplorerPane.GlyphIcon("right", secondary));
         style("Tree.expandedIcon", new ExplorerPane.GlyphIcon("down", secondary));
         // Group boxes read as Fluent cards: a semibold heading above a rounded outline.
         style("TitledBorder.border", new RoundBorder(stroke, 8, 6));
         style("TitledBorder.position", "ABOVE_TOP");
         style("TitledBorder.font", title(13f));
         style("TitledBorder.titleColor", text);
         style("ToolTip.font", font(Font.PLAIN, 12));
         style("OptionPane.background", Color.WHITE);
         style("Panel.background", Color.WHITE);
         flattenSurfaces();
      } catch(UnsupportedLookAndFeelException exception){
         System.out.println("Using the default Swing theme.");
      }
   }

   // Nimbus reads its region styles from every defaults table, so a key set with UIManager.put can lose
   // to the original entry. Writing straight into the look and feel's own table leaves one value per key.
   static void style(String key, Object value){
      UIManager.getLookAndFeelDefaults().put(key, value);
   }

   // Segoe UI on Windows; the closest sans-serif everywhere else.
   static Font font(int style, float size){
      return new Font(family, style, Math.round(size)).deriveFont(size);
   }

   // Windows titles use Semibold. Java only reaches it through the separate family name.
   static Font title(float size){
      Font semibold = new Font("Segoe UI Semibold", Font.PLAIN, Math.round(size));
      return semibold.getFamily().equals("Dialog") ? font(Font.BOLD, size) : semibold.deriveFont(size);
   }

   static Graphics2D smooth(Graphics g){
      Graphics2D pen = (Graphics2D) g;
      pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
      return pen;
   }

   // Keep Nimbus keyboard behavior, icons and sort arrows. Replace its shaded surfaces with flat Fluent ones.
   private static void flattenSurfaces(){
      for(Object key : new ArrayList<>(UIManager.getLookAndFeelDefaults().keySet())){
         String name = key.toString();
         Painter<JComponent> painter = null;
         boolean active = name.contains("Selected") || name.contains("Pressed") || name.contains("Sorted");
         boolean focus = name.contains("Focused");
         boolean over = name.contains("MouseOver");
         boolean off = name.contains("Disabled");
         if(name.startsWith("TableHeader:") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(over ? surface : Color.WHITE);
               g.fillRect(0, 0, w, h);
               g.setColor(stroke);
               g.drawLine(0, h-1, w-1, h-1);
               g.drawLine(w-1, 7, w-1, h-8);
            };
         } else if(name.startsWith("TabbedPane:TabbedPaneTab[") && name.endsWith(".backgroundPainter")){
            // Pivot tabs: no box, a short accent pill under the selected label.
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(Color.WHITE);
               g.fillRect(0, 0, w, h);
               if(over && !name.contains("Selected")){
                  g.setColor(surface);
                  g.fillRoundRect(2, 3, w-4, h-6, 8, 8);
               }
               if(name.contains("Selected")){
                  g.setColor(accent);
                  g.fillRoundRect(w/2 - 9, h-4, 18, 3, 3, 3);
               }
            };
         } else if(name.startsWith("TabbedPane:TabbedPaneTabArea") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(Color.WHITE);
               g.fillRect(0, 0, w, h);
               g.setColor(stroke);
               g.drawLine(0, h-1, w-1, h-1);
            };
         } else if(name.startsWith("ComboBox:\"ComboBox.arrowButton\"") && name.endsWith(".foregroundPainter")){
            // Nimbus turns arrow painters a quarter turn to face the popup, so a west chevron ends up pointing down.
            painter = (g, c, w, h) -> new ExplorerPane.GlyphIcon("left", off ? disabled : secondary).paintIcon(c, g, (w-16)/2, (h-16)/2);
         } else if(name.startsWith("ComboBox:\"ComboBox.arrowButton\"") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {};
         } else if(name.startsWith("ComboBox[") && name.endsWith(".backgroundPainter")){
            // A closed combo box looks like a standard Windows 11 button with a chevron.
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(off ? surface : active ? subtlePressed : over ? surface : new Color(251, 251, 251));
               g.fillRoundRect(2, 2, w-5, h-5, 8, 8);
               g.setColor(strokeStrong);
               g.drawRoundRect(2, 2, w-5, h-5, 8, 8);
               g.setColor(stroke);
               g.drawRoundRect(2, 2, w-5, h-6, 8, 8);
               if(focus){
                  g.setColor(accent);
                  g.drawRoundRect(1, 1, w-3, h-3, 9, 9);
               }
            };
         } else if(field(name) && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(off ? surface : Color.WHITE);
               g.fillRoundRect(2, 2, w-5, h-5, 8, 8);
            };
         } else if(field(name) && name.endsWith(".borderPainter")){
            // Fluent text box: light outline, darker bottom edge, thick accent edge while typing.
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(stroke);
               g.drawRoundRect(2, 2, w-5, h-5, 8, 8);
               Shape clip = g.getClip();
               g.clipRect(0, h-6, w, 6);
               g.setColor(focus ? accent : off ? stroke : fieldLine);
               g.drawRoundRect(2, 2, w-5, h-5, 8, 8);
               if(focus) g.fillRect(5, h-4, w-10, 2);
               g.setClip(clip);
            };
         } else if(name.startsWith("TextArea[") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(off ? surface : Color.WHITE);
               g.fillRect(0, 0, w, h);
            };
         } else if(name.startsWith("ScrollPane[") && name.endsWith(".borderPainter")){
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(stroke);
               g.drawRoundRect(0, 0, w-1, h-1, 8, 8);
            };
         } else if(name.startsWith("SplitPane:SplitPaneDivider") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(Color.WHITE);
               g.fillRect(0, 0, w, h);
            };
         } else if(name.startsWith("SplitPane:SplitPaneDivider") && name.endsWith(".foregroundPainter")){
            // A small rounded gripper instead of the Nimbus dots.
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(strokeStrong);
               if(w >= h) g.fillRoundRect(w/2 - 12, h/2 - 1, 24, 3, 3, 3);
               else g.fillRoundRect(w/2 - 1, h/2 - 12, 3, 24, 3, 3);
            };
         } else if(name.startsWith("Tree:TreeCell[") && name.contains("Selected") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(selected);
               g.fillRoundRect(0, 0, w, h, 6, 6);
            };
         } else if(name.startsWith("Tree:TreeCell[") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {};
         } else if((name.startsWith("MenuItem[MouseOver]") || name.startsWith("Menu[Enabled+Selected]")) && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               smooth(g);
               g.setColor(subtle);
               g.fillRoundRect(4, 2, w-8, h-4, 8, 8);
            };
         } else if(name.startsWith("PopupMenu[") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(Color.WHITE);
               g.fillRect(0, 0, w, h);
               g.setColor(stroke);
               g.drawRect(0, 0, w-1, h-1);
            };
         } else if(name.startsWith("ToolTip[") && name.endsWith(".backgroundPainter")){
            painter = (g, c, w, h) -> {
               g.setColor(surface);
               g.fillRect(0, 0, w, h);
               g.setColor(stroke);
               g.drawRect(0, 0, w-1, h-1);
            };
         }
         if(painter != null) style(name, painter);
      }
   }

   private static boolean field(String name){
      return name.startsWith("TextField[") || name.startsWith("FormattedTextField[") || name.startsWith("PasswordField[")
         || name.startsWith("Spinner:Panel:\"Spinner.formattedTextField\"[");
   }

   // Rounded outline used for cards, the address bar and the search box.
   static class RoundBorder extends AbstractBorder {
      final Color color;
      final int arc, pad;
      RoundBorder(Color color, int arc, int pad){ this.color = color; this.arc = arc; this.pad = pad; }
      public void paintBorder(Component c, Graphics g, int x, int y, int w, int h){
         Graphics2D pen = smooth(g.create());
         pen.setColor(color);
         pen.drawRoundRect(x, y, w-1, h-1, arc, arc);
         pen.dispose();
      }
      public Insets getBorderInsets(Component c){ return new Insets(pad, pad+2, pad, pad+2); }
      public Insets getBorderInsets(Component c, Insets insets){
         insets.set(pad, pad+2, pad, pad+2);
         return insets;
      }
   }

   // Thin Windows 11 scroll bars: no arrow buttons, a rounded thumb that widens under the pointer.
   public static class ThinScrollBarUI extends BasicScrollBarUI {
      public static ComponentUI createUI(JComponent component){ return new ThinScrollBarUI(); }

      protected JButton createDecreaseButton(int orientation){ return none(); }
      protected JButton createIncreaseButton(int orientation){ return none(); }
      private JButton none(){
         JButton button = new JButton();
         button.setPreferredSize(new Dimension(0, 0));
         button.setFocusable(false);
         return button;
      }

      public Dimension getPreferredSize(JComponent c){
         return scrollbar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(12, 48) : new Dimension(48, 12);
      }
      protected Dimension getMinimumThumbSize(){ return new Dimension(12, 28); }
      protected Dimension getMaximumThumbSize(){ return new Dimension(4096, 4096); }

      protected void paintTrack(Graphics g, JComponent c, Rectangle track){
         g.setColor(c.getParent() == null ? Color.WHITE : c.getParent().getBackground());
         g.fillRect(track.x, track.y, track.width, track.height);
      }

      protected void paintThumb(Graphics g, JComponent c, Rectangle thumb){
         if(thumb.isEmpty() || !scrollbar.isEnabled()) return;
         Graphics2D pen = smooth(g.create());
         int size = isThumbRollover() || isDragging ? 6 : 3;
         pen.setColor(isThumbRollover() || isDragging ? new Color(110, 110, 110) : new Color(170, 170, 170));
         if(scrollbar.getOrientation() == JScrollBar.VERTICAL)
            pen.fillRoundRect(thumb.x + (thumb.width - size)/2, thumb.y + 2, size, thumb.height - 4, size, size);
         else
            pen.fillRoundRect(thumb.x + 2, thumb.y + (thumb.height - size)/2, thumb.width - 4, size, size, size);
         pen.dispose();
      }
   }
}
