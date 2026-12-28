package dev.astris.arislite;
import org.json.JSONArray;
public class MemoryTest {
 public static void main(String[] args) throws Exception {
   Main.Memory m=new Main.Memory(null);
   assert m.context("hello").equals("hello");
   assert m.add("  student ").equals("Saved.");
   assert m.add("Student").equals("Already saved.");
   assert m.suggest("short answer").isEmpty();
   m=new Main.Memory(new JSONArray(m.save().toString()));
   assert m.context("hello").contains("student");
   assert m.suggest("short m").contains("short");
   assert m.notes.length()==1;
   assert m.suggest("in hinglish").isEmpty();
   assert m.suggest("hinglish mein").contains("Hinglish");
   for(int i=1;i<=11;i++) m.add("Note "+i);
   assert m.add("overflow").contains("full");
   m.notes.remove(0);
   assert !m.context("hi").contains("student");
   System.out.println("PASS");
 }
}
