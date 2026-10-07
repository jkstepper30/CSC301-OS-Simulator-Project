package model;

import java.util.TreeMap;

// a file or a directory in the in-memory file system
// directories use children, files use content (never both)
public class FileNode {

   // instance variables
   String name;
   boolean isDir;
   TreeMap<String, FileNode> children;   // treemap so ls comes out alphabetical
   String content;

   // metadata
   String owner;
   String permissions;
   int createdTime;
   int modifiedTime;

   public FileNode(String name, boolean isDir, String owner, int time){
      this.name = name;
      this.isDir = isDir;
      this.owner = owner;
      this.createdTime = time;
      this.modifiedTime = time;

      if(isDir){
         children = new TreeMap<String, FileNode>();
         permissions = "rwxr-xr-x";
      } else {
         content = "";
         permissions = "rw-r--r--";
      }
   }

   // methods
   public String getName(){
      return name;
   }

   public boolean isDir(){
      return isDir;
   }

   public TreeMap<String, FileNode> getChildren(){
      return children;
   }

   public String getContent(){
      return content;
   }

   public void setContent(String content, int time){
      this.content = content;
      this.modifiedTime = time;
   }

   public String getOwner(){
      return owner;
   }

   public String getPermissions(){
      return permissions;
   }

   // size is the number of characters, directories count as 0
   public int getSize(){
      if(isDir)
         return 0;
      return content.length();
   }

   public int getCreatedTime(){
      return createdTime;
   }

   public int getModifiedTime(){
      return modifiedTime;
   }

   public String toString(){
      if(isDir)
         return name + "/";
      return name;
   }
}
