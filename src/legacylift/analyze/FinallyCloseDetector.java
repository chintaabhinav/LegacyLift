package legacylift.analyze;

import legacylift.adt.ListInterface;
import legacylift.adt.StackInterface;
import legacylift.ds.LinkedStack;
import legacylift.scan.Token;
import legacylift.scan.TokenType;

/** Detects x.close() called inside a finally block, a sign that the code
    manages a resource by hand and is a try-with-resources candidate.
    Tracks brace depth; when "finally {" opens, its depth is pushed on our
    LinkedStack, and popped when that brace closes. A close() call while
    the stack is not empty is inside a finally block (nested ones too).
    Original (LegacyLift). */
final class FinallyCloseDetector implements Detector
{
   private final String file;
   private final ListInterface<Issue> issues;
   private final StackInterface<Integer> finallyDepths; // Depths of open finally blocks
   private int depth;            // Current brace depth
   private boolean finallyPending; // Saw "finally", waiting for its '{'
   private Token beforePrevious; // Token before window.previous (the receiver of close)

   FinallyCloseDetector(String file, ListInterface<Issue> issues)
   {
      this.file = file;
      this.issues = issues;
      finallyDepths = new LinkedStack<>();
      depth = 0;
   } // end constructor

   public void process(TokenWindow window)
   {
      Token token = window.current;
      if ((token.getType() == TokenType.KEYWORD) && token.getText().equals("finally"))
      {
         finallyPending = true;
      }
      else if (isSymbol(token, "{"))
      {
         depth++;
         if (finallyPending)
            finallyDepths.push(depth);
         finallyPending = false;
      }
      else if (isSymbol(token, "}"))
      {
         if (!finallyDepths.isEmpty() && (finallyDepths.peek() == depth))
            finallyDepths.pop();
         depth--;
      }
      else
      {
         finallyPending = false;
         boolean closeCall = (token.getType() == TokenType.IDENTIFIER)
                             && token.getText().equals("close")
                             && isSymbol(window.previous, ".") && isSymbol(window.next, "(");
         if (closeCall && !finallyDepths.isEmpty())
         {
            String receiver = (beforePrevious == null) ? "?" : beforePrevious.getText();
            issues.add(new Issue(file, token.getLine(), token.getColumn(), "FINALLY_CLOSE",
                                 Severity.MEDIUM, FixMode.MANUAL, receiver
                                 + ".close() in a finally block: use try-with-resources"));
         } // end if
      } // end if
      beforePrevious = window.previous;
   } // end process

   private static boolean isSymbol(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.SYMBOL)
             && token.getText().equals(text);
   } // end isSymbol
} // end FinallyCloseDetector
