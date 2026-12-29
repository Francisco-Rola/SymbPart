package thesis;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class CountingTest {
    static Pair<VertexRho, VertexPhi> access(String expression, int low, int high) {
        VertexRho rho = new VertexRho("1->" + expression);
        VertexPhi phi = new VertexPhi(rho.getVariables());
        for (String var : rho.getVariables()) phi.getPhi().put(var, new Pair<>(low, high));
        return new Pair<>(rho, phi);
    }

    @Test public void arithmeticPrecedence() {
        HashMap<String, Long> vars = new HashMap<>();
        vars.put("customerid", 4L);
        assertEquals(11, KeyExpression.parseRhoExpr("customerid * 3 - 1").eval(vars));
        assertEquals(8, KeyExpression.parseRhoExpr("customerid * (3 - 1)").eval(vars));
    }

    @Test public void bitmapKeysAboveUnsignedIntRangeRemainDistinct() {
        RoaringBitmapResidualSupport sets = new RoaringBitmapResidualSupport(null, false);
        Pair<VertexRho, VertexPhi> access = access("customerid * 4294967296", 0, 2);
        assertEquals(3, sets.materializeForAnalysis(access.getKey(), access.getValue()).getLongCardinality());
    }

    @Test public void unknownBackendIsAnError() {
        String previous = System.getProperty("symbpart.backend");
        try {
            System.setProperty("symbpart.backend", "typo");
            assertThrows(IllegalArgumentException.class, NewSplitter::useSolver);
        } finally {
            if (previous == null) System.clearProperty("symbpart.backend");
            else System.setProperty("symbpart.backend", previous);
        }
    }

    @Test public void missingSolverIsNotAZeroCount() {
        String previous = System.getProperty("symbpart.opensmt");
        try {
            System.setProperty("symbpart.opensmt", "target/no-such-solver");
            assertThrows(IllegalStateException.class, ProjectedCounter::new);
        } finally {
            if (previous == null) System.clearProperty("symbpart.opensmt");
            else System.setProperty("symbpart.opensmt", previous);
        }
    }

    @Test public void projectedCounting() {
        assumeTrue(NewSplitter.useSolver());
        ProjectedCounter counter = new ProjectedCounter();
        Pair<VertexRho, VertexPhi> a = access("customerid", 0, 4);
        Pair<VertexRho, VertexPhi> b = access("customerid", 3, 7);
        assertTrue(counter.intersects(a, b));
        assertFalse(counter.intersects(a, access("customerid", 5, 6)));
        assertEquals(2, counter.count(a, Collections.singletonList(b)));
        assertEquals(0, counter.count(a, Collections.singletonList(access("customerid", 5, 6))));
        assertEquals(5, counter.count(access("customerid + districtid", 0, 2), Collections.emptyList()));
        assertEquals(4, counter.count(access("2 * customerid - 1", 1, 4), Collections.emptyList()));
        a.getKey().splitRho(2, 4);
        assertEquals(2, counter.count(a, Collections.emptyList()));
    }
}
