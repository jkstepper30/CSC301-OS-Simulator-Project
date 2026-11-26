package dashboard;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;

// Windows 11 buttons with separate hover, pressed and keyboard-focus states.
// Three looks like WinUI: standard (default), "accent" for the main action and "subtle" for command bars.
public class CommandButtonUI extends BasicButtonUI {
   public static ComponentUI createUI(JComponent component){ return new CommandButtonUI(); }

   static JButton accent(JButton button){
      button.putClientProperty("style", "accent");
      button.setForeground(Color.WHITE);
      return button;
   }

   static JButton subtle(JButton button){
      button.putClientProperty("style", "subtle");
      return button;
   }

   protected void installDefaults(AbstractButton button){
      super.installDefaults(button);
      button.setOpaque(false);
      button.setContentAreaFilled(false);
      button.setRolloverEnabled(true);
      button.setForeground(WorkspaceTheme.text);
      button.setBorder(new EmptyBorder(6,12,6,12));
      button.setIconTextGap(8);
   }

   public void paint(Graphics g, JComponent component){
      AbstractButton button = (AbstractButton)component;
      ButtonModel model = button.getModel();
      Object style = button.getClientProperty("style");
      int w = component.getWidth()-1, h = component.getHeight()-1;
      Graphics2D pen = WorkspaceTheme.smooth(g.create());
      if("accent".equals(style)){
         pen.setColor(!button.isEnabled() ? WorkspaceTheme.disabled : model.isPressed() ? WorkspaceTheme.accentPressed
            : model.isRollover() ? WorkspaceTheme.accentHover : WorkspaceTheme.accent);
         pen.fillRoundRect(0,0,w,h,8,8);
         // Accent buttons keep a slightly darker bottom edge, like WinUI's elevation border.
         pen.setColor(new Color(0,0,0,40));
         pen.drawLine(3,h,w-3,h);
      } else if("subtle".equals(style)){
         if(button.isEnabled() && (model.isPressed() || model.isRollover())){
            pen.setColor(model.isPressed() ? WorkspaceTheme.subtlePressed : WorkspaceTheme.subtle);
            pen.fillRoundRect(0,0,w,h,8,8);
         }
      } else {
         pen.setColor(!button.isEnabled() ? WorkspaceTheme.surface : model.isPressed() ? new Color(245,245,245)
            : model.isRollover() ? WorkspaceTheme.surface : new Color(251,251,251));
         pen.fillRoundRect(0,0,w,h,8,8);
         pen.setColor(WorkspaceTheme.strokeStrong);
         pen.drawRoundRect(0,0,w,h,8,8);
         pen.setColor(WorkspaceTheme.stroke);
         pen.drawRoundRect(0,0,w,h-1,8,8);
      }
      if(button.isFocusOwner() && button.isFocusPainted()){
         pen.setColor("accent".equals(style) ? WorkspaceTheme.text : WorkspaceTheme.accent);
         pen.setStroke(new BasicStroke(1.5f));
         pen.drawRoundRect(1,1,w-2,h-2,8,8);
      }
      pen.dispose();
      super.paint(g,component);
   }

   // Pressed standard buttons dim their label; disabled ones go grey. Accent text stays white.
   protected void paintText(Graphics g, AbstractButton button, Rectangle area, String label){
      boolean accent = "accent".equals(button.getClientProperty("style"));
      Color color = accent ? Color.WHITE : !button.isEnabled() ? WorkspaceTheme.disabled
         : button.getModel().isPressed() ? WorkspaceTheme.secondary : button.getForeground();
      WorkspaceTheme.smooth(g).setColor(color);
      FontMetrics metrics = g.getFontMetrics();
      BasicGraphicsUtils.drawStringUnderlineCharAt(button, (Graphics2D)g, label, button.getDisplayedMnemonicIndex(),
         area.x + getTextShiftOffset(), area.y + metrics.getAscent() + getTextShiftOffset());
   }
}
