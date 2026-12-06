package legacylift.test;

import legacylift.scan.BalanceChecker;

/** A demo driver for BalanceChecker, in the style of LinkedBagDemo1.
    Tests the two expressions from Lecture 16 slide 19, plus empty,
    one-delimiter, many-delimiter, and edge cases.
    Original (LegacyLift). */
public class BalanceCheckerDemo
{
   public static void main(String[] args)
   {
      System.out.println("--- Lecture 16 slide 19 examples ---");
      test("[ a { b / (c - d) + e / ( f + g ) } - h]", true);
      test("{ a [ b + (c + 2) / d ] + e ) + f }", false);

      System.out.println("\n--- Empty ---");
      test("", true);
      test("no delimiters here", true);

      System.out.println("\n--- One delimiter ---");
      test("(", false);
      test(")", false);
      test("()", true);

      System.out.println("\n--- Many delimiters ---");
      test("{[()()]}", true);
      test("((((((((((x))))))))))", true);
      test("{[(])}", false);

      System.out.println("\n--- Edge cases ---");
      test("a + b)", false);       // close with nothing open
      test("(a + b", false);       // open left over at end
      test("(]", false);           // wrong pair
      test("}{", false);           // order matters
      test("x[0] = f(y);", true);  // Java-like code

      System.out.println("\nDone.");
   } // end main

   // Runs checkBalance and prints OK or ERROR against the expected result.
   private static void test(String expression, boolean expected)
   {
      boolean actual = BalanceChecker.checkBalance(expression);
      String label = (actual == expected) ? "OK    " : "ERROR ";
      System.out.println(label + "\"" + expression + "\" -> " + actual
                         + " (expected " + expected + ")");
   } // end test
} // end BalanceCheckerDemo
