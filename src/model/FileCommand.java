package model;

// one line from fs_script.txt, like "write /docs/notes.txt Hello OS"
public class FileCommand {

   // instance variables
   int lineNumber;
   String command;
   String path;
   String text;

   public FileCommand(int lineNumber, String command, String path, String text){
      this.lineNumber = lineNumber;
      this.command = command;
      this.path = path;
      this.text = text;
   }

   // methods
   public int getLineNumber(){
      return lineNumber;
   }

   public String getCommand(){
      return command;
   }

   public String getPath(){
      return path;
   }

   public String getText(){
      return text;
   }

   public String toString(){
      if(text.equals(""))
         return command + " " + path;
      return command + " " + path + " " + text;
   }
}
