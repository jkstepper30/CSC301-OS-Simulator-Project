/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 In Memory File Node
*/
package model;

import java.nio.charset.StandardCharsets;
import java.util.TreeMap;

// file data and metadata stay in RAM; directories store children alphabetically
public class FileNode {
   private String name;
   private boolean directory;
   private TreeMap<String, FileNode> children;
   private String content;
   private String owner;
   private String permissions;
   private int createdTime;
   private int modifiedTime;

   public FileNode(String name, boolean directory, String owner, int time){
      this.name = name;
      this.directory = directory;
      this.owner = owner;
      createdTime = time;
      modifiedTime = time;
      if(directory){
         children = new TreeMap<String, FileNode>();
         permissions = "rwxr-xr-x";
      } else {
         content = "";
         permissions = "rw-r--r--";
      }
   }

   public String getName(){ return name; }
   public boolean isDir(){ return directory; }
   public TreeMap<String, FileNode> getChildren(){ return children; }
   public String getContent(){ return content; }
   public String getOwner(){ return owner; }
   public String getPermissions(){ return permissions; }
   public int getCreatedTime(){ return createdTime; }
   public int getModifiedTime(){ return modifiedTime; }

   public void setContent(String value, int time){
      if(directory || value == null)
         throw new IllegalArgumentException("Only files can store text");
      content = value;
      modifiedTime = time;
   }

   public void setPermissions(String value, int time){
      if(value == null || !value.matches("[r-][w-][x-][r-][w-][x-][r-][w-][x-]"))
         throw new IllegalArgumentException("Permissions must contain nine rwx or - characters");
      permissions = value;
      modifiedTime = time;
   }

   public void touch(int time){ modifiedTime = time; }

   public int getSize(){
      if(directory) return 0;
      return content.getBytes(StandardCharsets.UTF_8).length;
   }

   public String toString(){
      if(directory) return name + "/";
      return name;
   }
}
