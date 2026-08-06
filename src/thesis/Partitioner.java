package thesis;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.ThreadLocalRandom;



// class responsible for partitioning graph and presenting output
public class Partitioner {
	
	// no partitions desired 
	private static int noParts = GraphBuilder.noP;
	
	// graph under partitioning
	private LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph;
	
	// splitter used
	private NewSplitter splitter;
	
	// mapping between vertex and part
	private LinkedHashMap<GraphVertex, Integer> vertexPart = new LinkedHashMap<>();
	
	// map that given a tx profile gives associated rules to part mapping
	LinkedHashMap<Integer,LinkedHashMap<Split, Integer>> splitRules = new LinkedHashMap<>();
	
	// default constructor for partitioner, receives a graph and stores it
	public Partitioner(LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph, NewSplitter splitter) {
		this.graph = graph;
		this.splitter = splitter;
	}

	public void partitionGraph() {
	    try {
	        ProcessBuilder pb = new ProcessBuilder(
	            "./resources/gpmetis",
	            "-ufactor=100",
	            "metis.txt",
	            String.valueOf(noParts)
	        );

	        pb.redirectErrorStream(true);

	        Process process = pb.start();

	        Scanner output = new Scanner(process.getInputStream());
	        while (output.hasNextLine()) {
	            System.out.println(output.nextLine());
	        }
	        output.close();

	        int exitCode = process.waitFor();

	        if (exitCode != 0) {
	            System.out.println("METIS failed with exit code " + exitCode);
	            return;
	        }

	        File metisOut = new File("metis.txt.part." + noParts);

	        if (!metisOut.exists()) {
	            throw new FileNotFoundException(
	                "Expected METIS output file not found: " + metisOut.getAbsolutePath()
	            );
	        }

	        Scanner myReader = new Scanner(metisOut);
	        int vertex = 1;

	        while (myReader.hasNextLine()) {
	            String data = myReader.nextLine();

	            for (Map.Entry<GraphVertex, ArrayList<GraphEdge>> entry : graph.entrySet()) {
	                if (vertex == entry.getKey().getVertexID()) {
	                    vertexPart.put(entry.getKey(), Integer.parseInt(data));
	                    vertex++;
	                    break;
	                }
	            }
	        }

	        myReader.close();

	    } catch (IOException | InterruptedException e) {
	        System.out.println("Error while running METIS command");
	        e.printStackTrace();
	    }

	    buildPartLogic();
	}
	
	// method that creates partitioning logic
	public void buildPartLogic() {
		// each vertex will lead to partition rules due to its splits
		for (Map.Entry<GraphVertex, Integer> entry : vertexPart.entrySet()) {
			// get partition
			int part = entry.getValue().intValue();
			// get txProfile
			int txProfile = entry.getKey().getTxProfile();
			// get splits
			ArrayList<Split> splits = entry.getKey().getSigma().getSplits();
			// build map between rules and part
			for (Split split: splits) {
				if (splitRules.containsKey(txProfile)) {
					splitRules.get(txProfile).put(split, part);
				}
				else {
					LinkedHashMap<Split, Integer> ruleToPart = new LinkedHashMap<>();
					ruleToPart.put(split, part);
					splitRules.put(txProfile, ruleToPart);
				}			
			}
		}
		// print out the partitioning results
		for (Map.Entry<Integer, LinkedHashMap<Split, Integer>> profileRules : splitRules.entrySet()) {
			System.out.println("Tx profile: " + profileRules.getKey());
			// print out all rules for profile
			for (Map.Entry<Split, Integer> rules : profileRules.getValue().entrySet()) {
				rules.getKey().printRule(rules.getValue());
			}
		}
	}

	// methos that returns part logic computed
	public LinkedHashMap<Integer,LinkedHashMap<Split, Integer>> getPartLogic() {
		return this.splitRules;
	}
	
	// method that retrieves number of parts used by partitioner
	public static int getNoParts() {
		return noParts;
	}
}
