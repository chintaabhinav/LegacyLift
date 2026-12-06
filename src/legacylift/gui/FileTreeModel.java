package legacylift.gui;

import java.io.File;
import java.nio.file.Path;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;

/** A JTree model of a project's .java files, built from FileWalker's list and
    stored in our ADTs (each node keeps its children in an AList; folders are
    found by path in a HashedDictionary). Swing's DefaultMutableTreeNode is
    not used because it stores children in a Vector.
    Original (LegacyLift). */
public class FileTreeModel implements TreeModel
{
   private final Node root;
   private final ListInterface<TreeModelListener> listeners;

   /** Builds the tree.
       Precondition: rootFolder and javaFiles are not null; every file is
       inside rootFolder.
       Postcondition: folders and files appear in the order of javaFiles.
       Time complexity: O(F x D) for F files at folder depth D.
       @param rootFolder  The project folder (the tree's root).
       @param javaFiles   The files to show, such as FileWalker's result.
       @throws IllegalArgumentException  if an argument is null. */
   public FileTreeModel(File rootFolder, ListInterface<File> javaFiles)
   {
      if ((rootFolder == null) || (javaFiles == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      root = new Node(rootFolder.getName(), rootFolder, true);
      listeners = new AList<>();

      DictionaryInterface<String, Node> folders = new HashedDictionary<>();
      Path rootPath = rootFolder.getAbsoluteFile().toPath().normalize();
      for (int position = 1; position <= javaFiles.getLength(); position++)
      {
         File file = javaFiles.getEntry(position);
         Path relative = rootPath.relativize(file.getAbsoluteFile().toPath().normalize());
         Node parent = root;
         String key = "";
         for (int part = 0; part < relative.getNameCount() - 1; part++) // Folders
         {
            String name = relative.getName(part).toString();
            key = key + "/" + name;
            Node folder = folders.getValue(key);
            if (folder == null)
            {
               folder = new Node(name, new File(parent.file, name), true);
               folders.add(key, folder);
               parent.children.add(folder);
            } // end if
            parent = folder;
         } // end for
         parent.children.add(new Node(file.getName(), file, false));
      } // end for
   } // end constructor

   /** Gets the root node (the project folder).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The root. */
   @Override
   public Object getRoot()
   {
      return root;
   } // end getRoot

   /** Gets a child of a node.
       Precondition: parent is a node of this tree; 0 &lt;= index &lt; its child count.
       Postcondition: unchanged. Time complexity: O(1).
       @param parent  A node.
       @param index   A 0-based child index.
       @return  The child node. */
   @Override
   public Object getChild(Object parent, int index)
   {
      return ((Node) parent).children.getEntry(index + 1);
   } // end getChild

   /** Gets how many children a node has.
       Precondition: parent is a node of this tree. Postcondition: unchanged.
       Time complexity: O(1).
       @param parent  A node.
       @return  The child count (0 for a file). */
   @Override
   public int getChildCount(Object parent)
   {
      return ((Node) parent).children.getLength();
   } // end getChildCount

   /** Sees whether a node is a file (a leaf).
       Precondition: node is a node of this tree. Postcondition: unchanged.
       Time complexity: O(1).
       @param node  A node.
       @return  True for a file, false for a folder. */
   @Override
   public boolean isLeaf(Object node)
   {
      return !((Node) node).folder;
   } // end isLeaf

   /** Gets the index of a child within its parent.
       Precondition: None. Postcondition: unchanged.
       Time complexity: O(c) for c children.
       @param parent  A node.
       @param child   A node.
       @return  The 0-based index, or -1 if child is not a child of parent
                (the TreeModel contract). */
   @Override
   public int getIndexOfChild(Object parent, Object child)
   {
      if ((parent == null) || (child == null))
         return -1;
      ListInterface<Node> children = ((Node) parent).children;
      for (int position = 1; position <= children.getLength(); position++)
      {
         if (children.getEntry(position) == child)
            return position - 1;
      } // end for
      return -1;
   } // end getIndexOfChild

   /** Not supported: the tree is read-only. Does nothing.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @param path      Ignored.
       @param newValue  Ignored. */
   @Override
   public void valueForPathChanged(TreePath path, Object newValue)
   {
      // Read-only tree
   } // end valueForPathChanged

   /** Registers a listener.
       Precondition: None. Postcondition: the listener is stored.
       Time complexity: O(1).
       @param listener  The listener. */
   @Override
   public void addTreeModelListener(TreeModelListener listener)
   {
      if (listener != null)
         listeners.add(listener);
   } // end addTreeModelListener

   /** Removes a listener.
       Precondition: None. Postcondition: the listener is no longer stored.
       Time complexity: O(L) for L listeners.
       @param listener  The listener. */
   @Override
   public void removeTreeModelListener(TreeModelListener listener)
   {
      for (int position = listeners.getLength(); position >= 1; position--)
      {
         if (listeners.getEntry(position) == listener)
            listeners.remove(position);
      } // end for
   } // end removeTreeModelListener

   /** A folder or file in the tree. Its toString is the name JTree shows. */
   public static final class Node
   {
      private final String name;
      private final File file;
      private final boolean folder;
      private final ListInterface<Node> children;

      private Node(String nodeName, File nodeFile, boolean isFolder)
      {
         name = nodeName;
         file = nodeFile;
         folder = isFolder;
         children = new AList<>();
      } // end constructor

      /** Gets the file or folder this node shows.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The file. */
      public File getFile()
      {
         return file;
      } // end getFile

      /** Gets the name JTree displays.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The file or folder name. */
      @Override
      public String toString()
      {
         return name;
      } // end toString
   } // end Node
} // end FileTreeModel
