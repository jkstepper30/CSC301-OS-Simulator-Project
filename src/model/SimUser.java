package model;

// a simulated user for the security manager
// NOT a real account, the password is just a demo string
public class SimUser {

   // instance variables
   String username;
   String role;
   String group;
   String demoPassword;
   boolean loggedIn = false;

   public SimUser(String username, String role, String group, String demoPassword){
      this.username = username;
      this.role = role;
      this.group = group;
      this.demoPassword = demoPassword;
   }

   // methods
   public String getUsername(){
      return username;
   }

   public String getRole(){
      return role;
   }

   public String getGroup(){
      return group;
   }

   public boolean checkPassword(String attempt){
      return demoPassword.equals(attempt);
   }

   public boolean isLoggedIn(){
      return loggedIn;
   }

   public void setLoggedIn(boolean loggedIn){
      this.loggedIn = loggedIn;
   }

   public String toString(){
      return username + " (" + role + ")";
   }
}
