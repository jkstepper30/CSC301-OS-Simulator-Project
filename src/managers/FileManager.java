/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Shared File Service
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimClock;
import engine.SimEvent;
import engine.SimTime;
import engine.SimulationController;
import model.FileCommand;
import model.FileNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;

// one serial file service; operations change the RAM tree only at completion
public class FileManager extends BaseManager implements EventParticipant {
   public static final String[] COMMANDS = {"mkdir", "ls", "mkfile", "write", "append", "cat", "rm", "rmdir"};
   private ArrayList<FileCommand> commands = new ArrayList<FileCommand>();
   private FileNode root = new FileNode("/", true, "student", 0);
   private SimulationController controller;
   private ArrayList<FileRequest> pending = new ArrayList<FileRequest>();
   private FileRequest active;
   private ArrayList<String[]> history = new ArrayList<String[]>();
   private boolean initialized;
   private long generation;
   private int successes;
   private int failures;
   private long bytesRead;
   private long bytesWritten;
   private int filesCreated;
   private int filesDeleted;
   private int directoriesCreated;
   private int directoriesDeleted;
   private long totalLatency;
   private long serviceTime;

   private static class FileRequest {
      String pid;
      String user;
      FileCommand command;
      int submitted;
      int latency;
      boolean parallel;

      FileRequest(String pid, String user, FileCommand command, int submitted, int latency){
         this.pid = pid;
         this.user = user;
         this.command = command;
         this.submitted = submitted;
         this.latency = latency;
      }
   }

   public FileManager(EventLog log, SimClock clock){
      super("File", log, clock);
      config.put("policy", "n/a");
      config.put("user", "student");
      config.put("mode", "script");
      config.put("opLatency", "1");
   }

   public String[] getPolicies(){ return new String[]{"n/a"}; }
   public ArrayList<FileCommand> getCommands(){ return new ArrayList<FileCommand>(commands); }
   public FileNode getRoot(){ return root; }
   public SimulationController getController(){ return controller; }
   public boolean hasPendingRequests(){ return active != null || !pending.isEmpty(); }
   public ArrayList<SimEvent> getEvents(){ return log.filter("File", ""); }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }

   private void ensureController(){
      if(controller == null){
         SimulationController local = new SimulationController(clock, log);
         local.addManager(this);
      }
   }

   public static boolean isCommand(String value){
      for(int i = 0; i < COMMANDS.length; i++){
         if(COMMANDS[i].equals(value)) return true;
      }
      return value.equals("chmod");
   }

   public static boolean needsText(String command){
      return command.equals("write") || command.equals("append");
   }

   public static boolean isKnownUser(String user){
      return "root".equals(user) || "student".equals(user) || "guest".equals(user);
   }

   private boolean canSelectUser(String user){
      SecurityManager security = SecurityManager.active(controller);
      if(security == null) return isKnownUser(user);
      return security.knowsUser(user);
   }

   private boolean administrator(String user){
      SecurityManager security = SecurityManager.active(controller);
      if(security == null) return "root".equals(user);
      return security.isAdministrator(user);
   }

   public boolean configure(HashMap<String, String> values){
      errors.clear();
      HashMap<String, String> next = new LinkedHashMap<String, String>(config);
      if(values == null){
         errors.add("Configuration is missing");
         return false;
      }
      for(String key : values.keySet()){
         if(!config.containsKey(key) || values.get(key) == null)
            errors.add("Unknown or missing setting: " + key);
         else
            next.put(key, values.get(key).trim());
      }
      try {
         if(!next.get("policy").equals("n/a")) throw new IllegalArgumentException("File policy must be n/a");
         if(!canSelectUser(next.get("user"))) throw new IllegalArgumentException("Unknown file user");
         if(!next.get("mode").equals("script") && !next.get("mode").equals("process"))
            throw new IllegalArgumentException("Mode must be script or process");
         int latency = SimTime.parseMillis(next.get("opLatency"));
         if(latency <= 0 || latency > 10000) throw new IllegalArgumentException("opLatency must be 0.1 to 1000 ms");
      } catch(IllegalArgumentException exception){
         errors.add(exception.getMessage());
      }
      if(!errors.isEmpty()) return false;
      config = next;
      reset();
      return true;
   }

   // normalization alone clamps at root; accepted commands reject above-root traversal
   public static String normalizePath(String path){
      if(path == null) return "/";
      String[] parts = path.split("/");
      ArrayList<String> stack = new ArrayList<String>();
      for(int i = 0; i < parts.length; i++){
         String part = parts[i];
         if(part.isEmpty() || part.equals(".")) continue;
         if(part.equals("..")){
            if(!stack.isEmpty()) stack.remove(stack.size() - 1);
         } else {
            stack.add(part);
         }
      }
      StringBuilder result = new StringBuilder();
      for(int i = 0; i < stack.size(); i++) result.append('/').append(stack.get(i));
      if(result.length() == 0) return "/";
      return result.toString();
   }

   private void validatePath(String path){
      if(!path.startsWith("/")) throw new IllegalArgumentException("Path must start with /");
      if(path.indexOf('\\') >= 0) throw new IllegalArgumentException("Use / separators in simulated paths");
      for(int i = 0; i < path.length(); i++){
         if(Character.isISOControl(path.charAt(i))) throw new IllegalArgumentException("Path contains a control character");
      }
      int depth = 0;
      String[] parts = path.split("/");
      for(int i = 0; i < parts.length; i++){
         if(parts[i].isEmpty() || parts[i].equals(".")) continue;
         if(parts[i].equals("..")){
            if(depth == 0) throw new IllegalArgumentException("Path cannot traverse above root");
            depth--;
         } else {
            depth++;
         }
      }
   }

   private int firstSpace(String value){
      for(int i = 0; i < value.length(); i++){
         if(Character.isWhitespace(value.charAt(i))) return i;
      }
      return -1;
   }

   private FileCommand parseCommand(String line, int number){
      if(line == null) throw new IllegalArgumentException("Command is missing");
      String value = line.stripLeading();
      int space = firstSpace(value);
      String operation = value;
      String rest = "";
      if(space >= 0){
         operation = value.substring(0, space);
         rest = value.substring(space + 1).stripLeading();
      }
      if(!isCommand(operation)) throw new IllegalArgumentException("Unknown command: " + operation);
      if(rest.isEmpty()) throw new IllegalArgumentException(operation + " needs a path");
      space = firstSpace(rest);
      String path = rest;
      String text = "";
      if(space >= 0){
         path = rest.substring(0, space);
         text = rest.substring(space + 1);
      }
      validatePath(path);
      if(needsText(operation) && text.isEmpty()) throw new IllegalArgumentException(operation + " needs text after the path");
      if(operation.equals("chmod")){
         text = text.trim();
         if(!text.matches("[r-][w-][x-][r-][w-][x-][r-][w-][x-]"))
            throw new IllegalArgumentException("chmod needs nine permissions, for example rw-r--r--");
      } else if(!needsText(operation) && !text.trim().isEmpty()){
         throw new IllegalArgumentException(operation + " does not take extra arguments");
      }
      return new FileCommand(number, operation, normalizePath(path), text, path);
   }

   public String validateCommand(String line){
      try {
         parseCommand(line, 0);
         return "";
      } catch(IllegalArgumentException exception){
         return exception.getMessage();
      }
   }

   public boolean load(String filePath){
      errors.clear();
      ArrayList<FileCommand> next = new ArrayList<FileCommand>();
      try {
         Path path = Path.of(filePath).toAbsolutePath().normalize();
         Path data = Path.of("data").toAbsolutePath().normalize();
         if(!path.startsWith(data) || !path.toRealPath().startsWith(data.toRealPath()))
            throw new IllegalArgumentException("File scripts must be inside data/");
         String source = Files.readString(path, StandardCharsets.UTF_8);
         if(source.startsWith("\uFEFF")) source = source.substring(1);
         String[] lines = source.split("\\R", -1);
         for(int i = 0; i < lines.length; i++){
            if(lines[i].trim().isEmpty() || lines[i].stripLeading().startsWith("#")) continue;
            try {
               next.add(parseCommand(lines[i], i + 1));
            } catch(IllegalArgumentException exception){
               errors.add("Line " + (i + 1) + ": " + exception.getMessage());
            }
         }
         if(next.isEmpty() && errors.isEmpty()) errors.add("Script has no commands");
         if(next.size() > 10000) errors.add("Script exceeds 10000 commands");
         if(errors.isEmpty()) inputSource = source;
      } catch(Exception exception){
         errors.add(exception.getMessage() == null ? "Could not read file script" : exception.getMessage());
      }
      if(!errors.isEmpty()) return false;
      commands = next;
      loaded = true;
      loadedFile = filePath;
      reset();
      return true;
   }

   // command text cannot supply a user; ProcessManager supplies its trusted mapping
   public boolean requestCommand(String pid, String user, String line){
      if(!config.get("mode").equals("process")){
         errors.clear();
         errors.add("Process file requests require mode=process");
         return false;
      }
      if(pid == null || pid.trim().isEmpty()){
         errors.clear();
         errors.add("Process ID is missing");
         return false;
      }
      return submit(pid, user, line, false);
   }

   public boolean requestParallel(String task, String user, String line){
      if(!config.get("mode").equals("process") || task == null || task.isBlank()
            || controller == null || !(controller.getManager("Parallel") instanceof ParallelManager)) return false;
      return submit(task, user, line, true);
   }

   public boolean queueCommand(String line){
      String user = getInteractiveUser();
      if(user.isEmpty()){
         errors.clear();
         try {
            FileCommand command = parseCommand(line, 0);
            SecurityManager.active(controller).checkSession(requiredAction(command.getCommand()), command.getPath());
            errors.add("Log into a demo account in Security Manager before queueing a command.");
         } catch(IllegalArgumentException exception){ errors.add(exception.getMessage()); }
         return false;
      }
      return submit("-", user, line, false);
   }

   public String getInteractiveUser(){
      SecurityManager policy = SecurityManager.active(controller);
      if(policy == null) return config.get("user");
      return policy.getSession();
   }

   private String requiredAction(String operation){
      if(operation.equals("ls") || operation.equals("cat")) return "file.read";
      return "file.write";
   }

   private boolean submit(String pid, String user, String line, boolean parallel){
      errors.clear();
      if(!canSelectUser(user)){
         errors.add("Unknown file user");
         return false;
      }
      FileCommand command;
      try {
         command = parseCommand(line, 0);
      } catch(IllegalArgumentException exception){
         errors.add(exception.getMessage());
         return false;
      }
      int latency = SimTime.parseMillis(config.get("opLatency"));
      if((long) clock.getTime() + (long) latency * (pending.size() + 2) > Integer.MAX_VALUE){
         errors.add("File service would exceed the simulation time range");
         return false;
      }
      ensureController();
      FileRequest request = new FileRequest(pid, user, command, clock.getTime(), latency);
      request.parallel = parallel;
      pending.add(request);
      if(controller.isFinished()) controller.setRunState("PAUSED");
      if(initialized){
         logRequest(request);
         startNext();
      }
      status = active == null ? "QUEUED" : "BUSY";
      return true;
   }

   public void initializeEvents(){
      if(initialized) return;
      initialized = true;
      if(config.get("mode").equals("script")){
         // Loaded script precedes commands queued manually before the first Run.
         ArrayList<FileRequest> manual = new ArrayList<FileRequest>(pending);
         pending.clear();
         int latency = SimTime.parseMillis(config.get("opLatency"));
         for(int i = 0; i < commands.size(); i++)
            pending.add(new FileRequest("-", config.get("user"), commands.get(i), clock.getTime(), latency));
         pending.addAll(manual);
      }
      for(int i = 0; i < pending.size(); i++) logRequest(pending.get(i));
      startNext();
   }

   private void logRequest(FileRequest request){
      logEvent("FILE_REQUEST", request.pid, request.command.getCommand(), "-", "QUEUED", "PENDING", 0,
         request.user + ": " + request.command.toString());
   }

   private void startNext(){
      if(active != null || pending.isEmpty()) return;
      active = pending.remove(0);
      status = "BUSY";
      controller.schedule(this, clock.getTime() + active.latency, SimulationController.COMPLETION, "FILE_COMPLETE", 0, generation);
   }

   public boolean isEventValid(ScheduledEvent event){
      return active != null && event.token == generation && event.type.equals("FILE_COMPLETE");
   }

   public void advanceTo(int time){
      // Only completion events change file data or counters.
   }

   public void handleEvent(ScheduledEvent event){
      if(!isEventValid(event)) return;
      FileRequest request = active;
      complete(request);
      active = null;
      if(request.parallel)
         ((ParallelManager) controller.getManager("Parallel")).completeExternalRequest(request.pid, "file");
      else if(!request.pid.equals("-") && controller.getManager("Process") instanceof ProcessManager)
         ((ProcessManager) controller.getManager("Process")).completeExternalRequest(request.pid, "file");
      startNext();
      if(active == null) status = "COMPLETE";
   }

   private boolean permitted(FileNode node, String user, int permission){
      if(administrator(user)) return true;
      int offset = 6;
      if(node.getOwner().equals(user)) offset = 0;
      // Group bits are stored for display; M3 uses owner and other only.
      return node.getPermissions().charAt(offset + permission) != '-';
   }

   // Check the original walk so /private/../public cannot bypass traversal rights.
   private String traversalProblem(FileCommand command, String user){
      String[] parts = command.getRawPath().split("/");
      ArrayList<FileNode> stack = new ArrayList<FileNode>();
      stack.add(root);
      for(int i = 0; i < parts.length; i++){
         String part = parts[i];
         if(part.isEmpty()) continue;
         FileNode current = stack.get(stack.size() - 1);
         if(!current.isDir()) return "not a directory";
         if(!permitted(current, user, 2)) return "permission denied: directory traversal";
         if(part.equals(".")) continue;
         if(part.equals("..")){
            if(stack.size() <= 1) return "path cannot traverse above root";
            stack.remove(stack.size() - 1);
         } else {
            FileNode child = current.getChildren().get(part);
            if(child == null){
               for(int j = i + 1; j < parts.length; j++){
                  if(!parts[j].isEmpty()) return "path not found";
               }
               return "";
            }
            stack.add(child);
         }
      }
      return "";
   }

   private FileNode findNode(String path){
      FileNode current = root;
      String[] parts = path.split("/");
      for(int i = 0; i < parts.length; i++){
         if(parts[i].isEmpty()) continue;
         if(!current.isDir()) return null;
         current = current.getChildren().get(parts[i]);
         if(current == null) return null;
      }
      return current;
   }

   private String parentPath(String path){
      int last = path.lastIndexOf('/');
      if(last <= 0) return "/";
      return path.substring(0, last);
   }

   private String leafName(String path){ return path.substring(path.lastIndexOf('/') + 1); }

   private String preflight(FileCommand command, String user){
      String operation = command.getCommand();
      String path = command.getPath();
      if(path.equals("/") && (operation.equals("rm") || operation.equals("rmdir"))) return "cannot remove root";
      String traversal = traversalProblem(command, user);
      if(!traversal.isEmpty()) return traversal;
      FileNode node = findNode(path);
      FileNode parent = findNode(parentPath(path));
      boolean create = operation.equals("mkdir") || operation.equals("mkfile");
      if(create){
         if(node != null) return "already exists";
         if(parent == null) return "parent path not found";
         if(!parent.isDir()) return "parent is not a directory";
         if(!permitted(parent, user, 1) || !permitted(parent, user, 2)) return "permission denied: parent write/execute";
         return "";
      }
      if(node == null) return "path not found";
      if(operation.equals("chmod")){
         if(!administrator(user) && !node.getOwner().equals(user)) return "permission denied: only owner or root may chmod";
         return "";
      }
      if(operation.equals("ls")){
         if(!node.isDir()) return "not a directory";
         if(!permitted(node, user, 0) || !permitted(node, user, 2)) return "permission denied: directory read/execute";
         return "";
      }
      if(operation.equals("rmdir")){
         if(!node.isDir()) return "not a directory";
         if(!node.getChildren().isEmpty()) return "directory not empty";
      } else if(node.isDir()){
         return "not a file";
      }
      if(operation.equals("rm") || operation.equals("rmdir")){
         if(!permitted(parent, user, 1) || !permitted(parent, user, 2)) return "permission denied: parent write/execute";
      } else if(operation.equals("cat")){
         if(!permitted(node, user, 0)) return "permission denied: file read";
      } else if(!permitted(node, user, 1)){
         return "permission denied: file write";
      }
      return "";
   }

   private void complete(FileRequest request){
      FileCommand command = request.command;
      String operation = command.getCommand();
      String path = command.getPath();
      String problem = preflight(command, request.user);
      String action = requiredAction(operation);
      boolean inodeAllows = !problem.startsWith("permission denied");
      if(!SecurityManager.checkFile(controller, request.user, action, path, inodeAllows) && inodeAllows)
         problem = "permission denied: role disallows " + action;
      String outcome = "OK";
      String output = "";
      int read = 0;
      int written = 0;
      int now = clock.getTime();
      if(!problem.isEmpty()){
         outcome = "ERROR";
         output = problem;
         failures++;
      } else {
         FileNode node = findNode(path);
         FileNode parent = findNode(parentPath(path));
         if(operation.equals("mkdir") || operation.equals("mkfile")){
            boolean directory = operation.equals("mkdir");
            parent.getChildren().put(leafName(path), new FileNode(leafName(path), directory, request.user, now));
            parent.touch(now);
            if(directory) directoriesCreated++;
            else filesCreated++;
            output = "created";
         } else if(operation.equals("write") || operation.equals("append")){
            String content = command.getText();
            if(operation.equals("append")) content = node.getContent() + content;
            written = command.getText().getBytes(StandardCharsets.UTF_8).length;
            node.setContent(content, now);
            output = "wrote " + written + " bytes";
         } else if(operation.equals("cat")){
            output = node.getContent();
            read = node.getSize();
         } else if(operation.equals("ls")){
            StringBuilder listing = new StringBuilder();
            for(String childName : node.getChildren().keySet()){
               if(listing.length() > 0) listing.append(' ');
               listing.append(childName);
               if(node.getChildren().get(childName).isDir()) listing.append('/');
            }
            output = listing.length() == 0 ? "(empty)" : listing.toString();
         } else if(operation.equals("chmod")){
            node.setPermissions(command.getText(), now);
            output = "permissions " + node.getPermissions();
         } else {
            parent.getChildren().remove(leafName(path));
            parent.touch(now);
            if(operation.equals("rmdir")) directoriesDeleted++;
            else filesDeleted++;
            output = "removed";
         }
         successes++;
         bytesRead += read;
         bytesWritten += written;
      }
      int latency = now - request.submitted;
      totalLatency += latency;
      serviceTime += request.latency;
      history.add(new String[]{"" + (history.size() + 1), SimTime.format(request.submitted), SimTime.format(now), request.pid,
         request.user, operation, path, outcome, output, SimTime.format(latency), "" + read, "" + written});
      logEvent("FILE_COMPLETE", request.pid, operation, "BUSY", "COMPLETE", outcome, request.latency,
         request.user + " " + path + ": " + output);
   }

   public void reset(){
      if(controller != null && !controller.isResetting()){
         controller.reset();
         return;
      }
      errors.clear();
      root = new FileNode("/", true, "student", 0);
      pending.clear();
      active = null;
      history.clear();
      initialized = false;
      generation++;
      successes = 0;
      failures = 0;
      bytesRead = 0;
      bytesWritten = 0;
      filesCreated = 0;
      filesDeleted = 0;
      directoriesCreated = 0;
      directoriesDeleted = 0;
      totalLatency = 0;
      serviceTime = 0;
      status = loaded ? "READY" : "NOT LOADED";
      if(controller == null) log.clear();
   }

   public void step(int time){
      ensureController();
      controller.setStopTime(time);
      controller.runToEnd();
   }

   public void run(int stopTime){ step(stopTime); }

   public String[] getTableHeaders(){ return new String[]{"Line", "Command", "Path", "Text"}; }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < commands.size(); i++){
         FileCommand command = commands.get(i);
         rows.add(new String[]{"" + command.getLineNumber(), command.getCommand(), command.getPath(), command.getText()});
      }
      return rows;
   }

   public String[] getHistoryHeaders(){
      return new String[]{"#", "Submitted (ms)", "Completed (ms)", "PID", "User", "Command", "Path", "Outcome", "Output", "Latency (ms)", "Bytes read", "Bytes written"};
   }

   public ArrayList<String[]> getHistoryRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < history.size(); i++) rows.add(history.get(i).clone());
      return rows;
   }

   public String[] getTreeHeaders(){
      return new String[]{"Path", "Type", "Owner", "Permissions", "Size (bytes)", "Created (ms)", "Modified (ms)"};
   }

   public ArrayList<String[]> getTreeRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      addTreeRows(root, "/", rows);
      return rows;
   }

   private void addTreeRows(FileNode node, String path, ArrayList<String[]> rows){
      String type = node.isDir() ? "directory" : "file";
      rows.add(new String[]{path, type, node.getOwner(), node.getPermissions(), "" + node.getSize(),
         SimTime.format(node.getCreatedTime()), SimTime.format(node.getModifiedTime())});
      if(node.isDir()){
         for(String name : node.getChildren().keySet()){
            String childPath = path.equals("/") ? "/" + name : path + "/" + name;
            addTreeRows(node.getChildren().get(name), childPath, rows);
         }
      }
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> result = new LinkedHashMap<String, String>();
      int files = 0;
      int directories = 0;
      long storage = 0;
      ArrayList<String[]> tree = getTreeRows();
      for(int i = 0; i < tree.size(); i++){
         if(tree.get(i)[1].equals("directory")) directories++;
         else {
            files++;
            storage += Long.parseLong(tree.get(i)[4]);
         }
      }
      int count = successes + failures;
      result.put("commands loaded (count)", "" + commands.size());
      result.put("completed operations (count)", "" + count);
      result.put("successful operations (count)", "" + successes);
      result.put("failed operations (count)", "" + failures);
      result.put("queued requests (count)", "" + pending.size());
      result.put("active requests (count)", active == null ? "0" : "1");
      result.put("bytes read", "" + bytesRead);
      result.put("bytes written", "" + bytesWritten);
      result.put("files created (count)", "" + filesCreated);
      result.put("files deleted (count)", "" + filesDeleted);
      result.put("directories created (count)", "" + directoriesCreated);
      result.put("directories deleted (count)", "" + directoriesDeleted);
      result.put("files (count)", "" + files);
      result.put("directories including root (count)", "" + directories);
      result.put("storage used (bytes)", "" + storage);
      result.put("total service time (ms)", SimTime.format((int) serviceTime));
      result.put("average request latency (ms)", String.format(Locale.ROOT, "%.4f", count == 0 ? 0 : totalLatency / (10.0 * count)));
      String[] operations = {"mkdir", "ls", "mkfile", "write", "append", "cat", "rm", "rmdir", "chmod"};
      for(int i = 0; i < operations.length; i++){
         int operationCount = 0;
         int operationSuccesses = 0;
         long latency = 0;
         for(int j = 0; j < history.size(); j++){
            String[] row = history.get(j);
            if(row[5].equals(operations[i])){
               operationCount++;
               if(row[7].equals("OK")) operationSuccesses++;
               latency += SimTime.parseMillis(row[9]);
            }
         }
         result.put(operations[i] + " operations (count)", "" + operationCount);
         result.put(operations[i] + " successful (count)", "" + operationSuccesses);
         result.put(operations[i] + " failed (count)", "" + (operationCount - operationSuccesses));
         result.put(operations[i] + " average latency (ms)", String.format(Locale.ROOT, "%.4f", operationCount == 0 ? 0 : latency / (10.0 * operationCount)));
      }
      result.put("permission model", "owner/other; group bits stored but not used; root bypass");
      return result;
   }

   public String snapshot(){
      return "File tree: " + getTreeRows().size() + " nodes; " + metrics().toString();
   }

   private String csvCell(String value){
      if(value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r"))
         return "\"" + value.replace("\"", "\"\"") + "\"";
      return value;
   }

   public String export(String format){
      if(!"csv".equalsIgnoreCase(format)) return "Only CSV export is supported";
      StringBuilder csv = new StringBuilder();
      ArrayList<String[]> rows = new ArrayList<String[]>();
      rows.add(getHistoryHeaders());
      rows.addAll(getHistoryRows());
      for(int i = 0; i < rows.size(); i++){
         for(int j = 0; j < rows.get(i).length; j++){
            if(j > 0) csv.append(',');
            csv.append(csvCell(rows.get(i)[j]));
         }
         csv.append('\n');
      }
      return csv.toString();
   }
}
