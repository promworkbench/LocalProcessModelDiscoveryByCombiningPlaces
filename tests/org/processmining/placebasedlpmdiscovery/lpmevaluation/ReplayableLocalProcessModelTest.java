package org.processmining.placebasedlpmdiscovery.lpmevaluation;

import org.apache.commons.math3.util.Pair;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

public class ReplayableLocalProcessModelTest {

    @Test
    public void givenSeqAbc_whenRevert_thenSeqCba() {
        // a is 1, b is 2, c is 3
        ReplayableLocalProcessModel replayableLocalProcessModel = new ReplayableLocalProcessModel();
        replayableLocalProcessModel.addConstraint("1", 0, new HashSet<>(Collections.singletonList(2)),
                new HashSet<>(Collections.singletonList(1)));
        replayableLocalProcessModel.addConstraint("2", 0, new HashSet<>(Collections.singletonList(3)),
                new HashSet<>(Collections.singletonList(2)));

        ReplayableLocalProcessModel actual = replayableLocalProcessModel.revert();

        ReplayableLocalProcessModel expected = new ReplayableLocalProcessModel();
        expected.addConstraint("1", 0, new HashSet<>(Collections.singletonList(1)),
                new HashSet<>(Collections.singletonList(2)));
        expected.addConstraint("2", 0, new HashSet<>(Collections.singletonList(2)),
                new HashSet<>(Collections.singletonList(3)));
        Assert.assertEquals(expected, actual);
    }

    @Test
    public void givenSeqAOrBc_whenRevert_thenOrBcSeqA() {
        // a is 1, b is 2, c is 3
        ReplayableLocalProcessModel replayableLocalProcessModel = new ReplayableLocalProcessModel();
        replayableLocalProcessModel.addConstraint("1", 0, new HashSet<>(Arrays.asList(2, 3)),
                new HashSet<>(Collections.singletonList(1)));

        ReplayableLocalProcessModel actual = replayableLocalProcessModel.revert();

        ReplayableLocalProcessModel expected = new ReplayableLocalProcessModel();
        expected.addConstraint("1", 0, new HashSet<>(Collections.singletonList(1)),
                new HashSet<>(Arrays.asList(2, 3)));
        Assert.assertEquals(expected, actual);
    }

    @Test
    public void givenChoiceInPlace_whenOnlyOneInputFires_thenOnlyItsPassageIsUsed() {
        // a is 1, b is 2, c is 3; the place {a, b} -> c
        ReplayableLocalProcessModel rlpm = new ReplayableLocalProcessModel();
        rlpm.addTransition(1, false);
        rlpm.addTransition(2, false);
        rlpm.addTransition(3, false);
        rlpm.addConstraint("1", 0, new HashSet<>(Collections.singletonList(3)),
                new HashSet<>(Arrays.asList(1, 2)));

        Assert.assertTrue(rlpm.fire(1));
        Assert.assertTrue(rlpm.fire(3));

        // b never fired, so b -> c must not be marked as used
        Assert.assertEquals(Collections.singleton(new Pair<>(1, 3)), rlpm.getUsedPassages());
    }

    @Test
    public void givenDoubleChoicePlace_whenReplayed_thenPassagesFollowTheConsumedTokens() {
        // a is 1, b is 2, c is 3, d is 4; the place {a, b} -> {c, d} replaying a d b c
        ReplayableLocalProcessModel rlpm = new ReplayableLocalProcessModel();
        for (int t = 1; t <= 4; ++t)
            rlpm.addTransition(t, false);
        rlpm.addConstraint("1", 0, new HashSet<>(Arrays.asList(3, 4)), new HashSet<>(Arrays.asList(1, 2)));

        for (int t : new int[]{1, 4, 2, 3})
            Assert.assertTrue(rlpm.fire(t));

        // d consumed the token of a, and c the token of b; a -> c and b -> d never happened, although a fired
        // before c
        Assert.assertEquals(new HashSet<>(Arrays.asList(new Pair<>(1, 4), new Pair<>(2, 3))),
                rlpm.getUsedPassages());
    }
}
