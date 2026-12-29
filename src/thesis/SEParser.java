package thesis;

import java.io.*;
import java.util.*;

// class responsible for parsing through SE file and generating vertices
public class SEParser {
  // list of vertices obtained from parsing SE file
  private final ArrayList<Vertex> vertices = new ArrayList<>();

  // default constructor for parser, takes files to read as input
  public SEParser(String[] files) throws IOException {

    int txProfile = 1;
    for (String file : files) {
      try (BufferedReader input =
          java.nio.file.Files.newBufferedReader(java.nio.file.Paths.get(file))) {
        buildVertices(input, txProfile++);
      } catch (IOException | IndexOutOfBoundsException problem) {
        throw new IOException("Cannot parse profile " + file, problem);
      }
    }
  }

  private static String requiredLine(BufferedReader file) throws IOException {
    String value = file.readLine();
    if (value == null) throw new EOFException("Incomplete symbolic profile");
    return value;
  }

  private void buildVertices(BufferedReader file, int txProfile) throws IOException {
    String line;
    // iterator for empty branches
    int emptyBranch = 0;
    // hashmap to represent SE tree
    LinkedHashMap<String, SETreeNode> tree = new LinkedHashMap<>();
    // root must have different behavior
    boolean root = true;
    // iterate SE file
    while ((line = file.readLine()) != null) {
      // check for new nodes
      if (line.startsWith("[PC")) {
        // path condition identifier for this node
        String pc = line.substring(line.indexOf("[") + 1, line.indexOf("]"));
        // check if root
        if (root) {
          // in root first line is its RWSet tag, discard it
          line = requiredLine(file);
          if (line.contains("RWSET"))
            // obtain left subtree if it exists
            line = requiredLine(file);
        } else {
          // outside of root node next line is children info
          line = requiredLine(file);
        }
        // check for children
        if (line.startsWith("  --> [PC")) {
          // node has children, get both path conditions
          String pcLeft = line.substring(line.indexOf("[") + 1, line.indexOf("]"));
          // second pc might be empty if no new further accesses, check if it exists
          String pcRight = "#" + emptyBranch;
          line = requiredLine(file);
          if (line.startsWith("  --> [PC")) {
            // there is a right children
            pcRight = line.substring(line.indexOf("[") + 1, line.indexOf("]"));
          } else {
            // empty branch found
            tree.put("#" + emptyBranch, new SETreeNode(null, null));
            emptyBranch++;
          }
          // create node
          SETreeNode node = new SETreeNode(pcLeft, pcRight);
          // root rwset is in the end of the file
          if (!root) {
            // read all lines until rwset
            while (!requiredLine(file).startsWith("[RWSET"))
              ;
            // get next line with read or write set info
            line = requiredLine(file);
            // check if there is a read set
            if (line.startsWith("R:")) {
              node = getRSet(line, node);
              line = requiredLine(file);
            }
            // check if there is a write set
            if (line.startsWith("W:")) node = getWSet(line, node);
            // add node to the tree
            tree.put(pc, node);
          } else {
            // disable root
            root = false;
            // add root to tree
            tree.put("root", node);
          }

        } else {
          // node has no children, read until rwSet is found
          SETreeNode node = new SETreeNode(null, null);
          while (!requiredLine(file).startsWith("[RWSET"))
            ;
          // get next line with read or write set info
          line = requiredLine(file);
          // check if there is a read set
          if (line.startsWith("R:")) {
            node = getRSet(line, node);
            line = requiredLine(file);
          }
          // check if there is a write set
          if (line.startsWith("W:")) node = getWSet(line, node);
          // add node to the tree, if root add tag
          if (root) {
            tree.put("root", node);
          } else {
            tree.put(pc, node);
          }
        }
      }
      // root read write set need sto be consumed too, only applies if root has children
      else if (line.startsWith("[RWSET")) {
        SETreeNode rootNode = tree.get("root");
        // check if root is a leaf itself
        if (rootNode == null) throw new IOException("Access set without root");
        if (!rootNode.isLeaf()) {
          // get next line with read or write set info
          line = requiredLine(file);
          // check if there is a read set
          rootNode = getRSet(line, rootNode);
          // check if there is a write set
          line = requiredLine(file);
          rootNode = getWSet(line, rootNode);
          // add node to the tree
          tree.put("root", rootNode);
        }
      }
    }
    if (tree.isEmpty()) throw new IOException("Empty symbolic profile " + txProfile);
    // merge all tree leaves into a single vertex
    mergeTree(tree, txProfile);
  }

  // method that merges all tree leaves into a single vertex
  public void mergeTree(LinkedHashMap<String, SETreeNode> tree, int txProfile) {
    // create new Vertex
    Vertex vertex = new Vertex(txProfile);
    // go over tree
    for (Map.Entry<String, SETreeNode> leaf : tree.entrySet()) {
      // get read set
      HashSet<String> rSet = leaf.getValue().getReadSet();
      // get write set
      HashSet<String> wSet = leaf.getValue().getWriteSet();
      // add readSet if it exists
      if (rSet != null) {
        vertex.addToReadSet(rSet);
      }
      // add writeSet if it exists
      if (wSet != null) {
        vertex.addToWriteSet(wSet);
      }
    }

    // add vertex to vertices
    vertices.add(vertex);
  }

  private static HashSet<String> accesses(String line) {
    HashSet<String> values = new HashSet<>();
    for (String formula : line.substring(2).trim().split(", ")) {
      if (!formula.isEmpty())
        values.add(formula.replaceAll("ol_supply_w_id\\[\\d+\\]", "warehouse_id"));
    }
    return values;
  }

  private SETreeNode getRSet(String line, SETreeNode node) {
    if (line.startsWith("R:")) node.setReadSet(accesses(line));
    return node;
  }

  private SETreeNode getWSet(String line, SETreeNode node) {
    if (line.startsWith("W:")) node.setWriteSet(accesses(line));
    return node;
  }

  public ArrayList<Vertex> getVertices() {
    return new ArrayList<>(vertices);
  }
}
