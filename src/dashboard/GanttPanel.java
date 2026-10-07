package dashboard;

import managers.ProcessManager;
import model.GanttSlice;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;

// draws the CPU gantt chart (FCFS preview for milestone 1)
// every block has its label written in it so it doesnt rely on color alone
public class GanttPanel extends JPanel {

   // colors for the processes, IDLE is light grey and CS is dark grey
   static final Color[] COLORS = {
      new Color(86, 132, 207), new Color(232, 145, 76), new Color(102, 176, 110), new Color(176, 112, 196),
      new Color(214, 99, 120), new Color(70, 170, 180), new Color(190, 170, 80), new Color(140, 140, 160)
   };

   // instance variables
   ProcessManager pm;

   public GanttPanel(ProcessManager pm){
      this.pm = pm;
      setPreferredSize(new Dimension(600, 140));
      setBackground(Color.WHITE);
   }

   // methods
   public void paintComponent(Graphics g){
      super.paintComponent(g);

      g.setColor(Color.BLACK);
      g.setFont(new Font("SansSerif", Font.BOLD, 13));
      g.drawString("CPU Gantt chart preview - FCFS, time in ms (other policies in milestone 2)", 15, 35);

      if(pm.getProcesses().size() == 0){
         g.setFont(new Font("SansSerif", Font.PLAIN, 12));
         g.drawString("Load processes to see the chart.", 15, 65);
         return;
      }

      ArrayList<GanttSlice> chart = pm.fcfsPreview();
      int end = chart.get(chart.size() - 1).getEnd();
      int left = 15;
      int top = 50;
      int barHeight = 40;
      double scale = (getWidth() - 40) / (double) end;

      g.setFont(new Font("SansSerif", Font.PLAIN, 11));
      for(int i = 0; i < chart.size(); i++){
         GanttSlice s = chart.get(i);
         int x = left + (int) (s.getStart() * scale);
         int w = (int) (s.getLength() * scale);

         g.setColor(colorFor(s.getLabel()));
         g.fillRect(x, top, w, barHeight);
         g.setColor(Color.BLACK);
         g.drawRect(x, top, w, barHeight);

         // label inside the block if it fits
         if(w > 18)
            g.drawString(s.getLabel(), x + 4, top + 24);

         // time tick under the start of each block
         g.drawString("" + s.getStart(), x - 2, top + barHeight + 15);
      }
      g.drawString("" + end, left + (int) (end * scale) - 4, top + barHeight + 15);
      g.drawString("Legend: each block = pid, IDLE = cpu idle, CS = context switch", left, top + barHeight + 35);
   }

   private Color colorFor(String label){
      if(label.equals("IDLE"))
         return new Color(225, 225, 225);
      if(label.equals("CS"))
         return new Color(120, 120, 120);

      // same color every time for the same process (based on its input order)
      for(int i = 0; i < pm.getProcesses().size(); i++){
         if(pm.getProcesses().get(i).getPid().equals(label))
            return COLORS[i % COLORS.length];
      }
      return Color.GRAY;
   }
}
