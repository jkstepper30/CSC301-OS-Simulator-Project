/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Process Input JSON Reader
*/
package engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;

// a small strict JSON reader for process files; no external algorithm/parser library
public class SimpleJson {
   private String text;
   private int position = 0;

   public SimpleJson(String text){
      this.text = text;
   }

   public Object read(){
      Object value = value();
      space();
      if(position != text.length())
         fail("Unexpected text after JSON");
      return value;
   }

   private void space(){
      while(position < text.length() && Character.isWhitespace(text.charAt(position)))
         position++;
   }

   private void fail(String message){
      throw new IllegalArgumentException(message + " at character " + (position + 1));
   }

   private Object value(){
      space();
      if(position == text.length())
         fail("Missing JSON value");
      char ch = text.charAt(position);
      if(ch == '{')
         return object();
      if(ch == '[')
         return array();
      if(ch == '"')
         return string();
      int start = position;
      while(position < text.length() && ",]} \t\r\n".indexOf(text.charAt(position)) < 0)
         position++;
      String word = text.substring(start, position);
      if(word.equals("null"))
         return null;
      if(word.equals("true") || word.equals("false"))
         return Boolean.valueOf(word);
      if(!word.matches("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?"))
         fail("Invalid JSON value");
      return word;
   }

   private LinkedHashMap<String, Object> object(){
      LinkedHashMap<String, Object> result = new LinkedHashMap<String, Object>();
      position++;
      space();
      if(take('}'))
         return result;
      while(true){
         space();
         if(position == text.length() || text.charAt(position) != '"')
            fail("Expected an object key");
         String key = string();
         space();
         if(!take(':'))
            fail("Expected colon");
         if(result.containsKey(key))
            fail("Duplicate key " + key);
         result.put(key, value());
         space();
         if(take('}'))
            return result;
         if(!take(','))
            fail("Expected comma or closing brace");
      }
   }

   private ArrayList<Object> array(){
      ArrayList<Object> result = new ArrayList<Object>();
      position++;
      space();
      if(take(']'))
         return result;
      while(true){
         result.add(value());
         space();
         if(take(']'))
            return result;
         if(!take(','))
            fail("Expected comma or closing bracket");
      }
   }

   private boolean take(char ch){
      if(position < text.length() && text.charAt(position) == ch){
         position++;
         return true;
      }
      return false;
   }

   private String string(){
      position++;
      StringBuilder result = new StringBuilder();
      while(position < text.length()){
         char ch = text.charAt(position++);
         if(ch == '"')
            return result.toString();
         if(ch < 32)
            fail("Control character in JSON string");
         if(ch == '\\'){
            if(position == text.length())
               fail("Unfinished escape");
            char escaped = text.charAt(position++);
            if(escaped == '"' || escaped == '\\' || escaped == '/'){
               result.append(escaped);
            } else if(escaped == 'n'){
               result.append('\n');
            } else if(escaped == 'r'){
               result.append('\r');
            } else if(escaped == 't'){
               result.append('\t');
            } else if(escaped == 'b'){
               result.append('\b');
            } else if(escaped == 'f'){
               result.append('\f');
            } else if(escaped == 'u'){
               if(position + 4 > text.length())
                  fail("Unfinished Unicode escape");
               try {
                  result.append((char) Integer.parseInt(text.substring(position, position + 4), 16));
               } catch (NumberFormatException e){
                  fail("Invalid Unicode escape");
               }
               position += 4;
            } else {
               fail("Invalid string escape");
            }
         } else {
            result.append(ch);
         }
      }
      fail("Unterminated string");
      return "";
   }
}
