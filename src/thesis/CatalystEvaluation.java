package thesis;

public class CatalystEvaluation {

  Partitioner partitioner;

  public CatalystEvaluation(Partitioner partitioner) {
    this.partitioner = partitioner;
  }

  public void evaluateCatalyst(int workload, int warehouses, int noP) {
    // TPCC
    if (workload == 1) {
      TPCCWorkloadGenerator tpcc = new TPCCWorkloadGenerator(warehouses - 1);
      tpcc.evaluateCatalystTPCC(100000, noP, partitioner.getPartLogic());
    }
    // RUBIS
    else {
      RubisWorkloadGenerator rubis = new RubisWorkloadGenerator();
      rubis.evaluateCatalystRubis(100000, noP, partitioner.getPartLogic());
    }
  }
}
