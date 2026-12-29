.PHONY: regression schism-smoke test test-solver demo demo-solver tpcc rubis
MVN ?= mvn
BACKEND ?= bitmap
PARTS ?= 2
WAREHOUSES ?= 1
OUTPUT ?= target/symbpart
PROFILES ?= profiles
PLAN_FLAGS = "-Dsymbpart.output=$(OUTPUT)" "-Dsymbpart.profiles=$(PROFILES)"

test:
	$(MVN) -B test

test-solver:
	$(MVN) -B test -Dsymbpart.backend=solver

demo:
	$(MVN) -q compile exec:java -Dexec.args=demo -Dsymbpart.backend=$(BACKEND) $(PLAN_FLAGS)

demo-solver:
	$(MAKE) demo BACKEND=solver

tpcc:
	$(MVN) -q compile exec:java -Dexec.args="plan tpcc $(WAREHOUSES) $(PARTS)" -Dsymbpart.backend=$(BACKEND) $(PLAN_FLAGS)

rubis:
	$(MVN) -q compile exec:java -Dexec.args="plan rubis $(PARTS)" -Dsymbpart.backend=$(BACKEND) $(PLAN_FLAGS)

regression:
	$(MAKE) tpcc BACKEND=bitmap WAREHOUSES=1 PARTS=2 OUTPUT=target/regression/tpcc
	$(MAKE) rubis BACKEND=bitmap PARTS=2 OUTPUT=target/regression/rubis
	@set -e; for workload in tpcc rubis; do \
		cmp tests/fixtures/$$workload.graph target/regression/$$workload/metis.txt; \
		cmp tests/fixtures/$$workload.parts target/regression/$$workload/metis.txt.part.2; \
		echo "$$workload graph and assignments match"; \
	done

SCHISM_FLAGS = -Dsymbpart.seed=17 -Dsymbpart.trainingTransactions=40 -Dsymbpart.evaluationTransactions=100
schism-smoke:
	$(MVN) -q compile exec:java -Dexec.args="1 2 1" $(SCHISM_FLAGS) $(PLAN_FLAGS)
	$(MVN) -q compile exec:java -Dexec.args="1 2 7" $(SCHISM_FLAGS) $(PLAN_FLAGS)
