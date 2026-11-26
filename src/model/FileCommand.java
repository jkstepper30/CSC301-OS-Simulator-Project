/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Parsed File Command
*/
package model;

// rawPath retains traversal checks even when the displayed path is normalized
public class FileCommand {
   private int lineNumber;
   private String command;
   private String path;
   private String text;
   private String rawPath;

   public FileCommand(int lineNumber, String command, String path, String text){
      this(lineNumber, command, path, text, path);
   }

   public FileCommand(int lineNumber, String command, String path, String text, String rawPath){
      this.lineNumber = lineNumber;
      this.command = command;
      this.path = path;
      this.text = text;
      this.rawPath = rawPath;
   }

   public int getLineNumber(){ return lineNumber; }
   public String getCommand(){ return command; }
   public String getPath(){ return path; }
   public String getText(){ return text; }
   public String getRawPath(){ return rawPath; }

   public String toString(){
      if(text.isEmpty()) return command + " " + rawPath;
      return command + " " + rawPath + " " + text;
   }
}
