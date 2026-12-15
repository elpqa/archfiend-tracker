import archfiend.Parser;
class TestArchfiendParser {
 public static void main(String[] args) {
   String[] messages = {
     "WOMP WOMP! You just DELETED a Umber Key x2!",
     "WOMP WOMP! You just DELETED a ✦ Flawless Peridot Gemstone!",
     "JACKPOT! You just DOUBLED a ✦ Flawless Onyx Gemstone!",
     "JACKPOT! You just DOUBLED a Tungsten Key x2!"
   };
   String[] names = {"Umber Key", "Flawless Peridot Gemstone", "Flawless Onyx Gemstone", "Tungsten Key"};
   int[] qty = {2,1,1,2};
   for (int i=0;i<messages.length;i++) {
     var roll=Parser.parse(messages[i]);
     if(roll==null) throw new AssertionError(messages[i]);
     var stack=Parser.stack(roll.item());
     if(!stack.name().equals(names[i]) || stack.quantity()!=qty[i])throw new AssertionError(stack);
   }
   System.out.println("4 parser regression cases passed");
 }
}
