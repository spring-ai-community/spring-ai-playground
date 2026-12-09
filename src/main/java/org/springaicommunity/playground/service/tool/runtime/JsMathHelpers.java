/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springaicommunity.playground.service.tool.runtime;

import org.apache.commons.math3.distribution.TDistribution;
import org.apache.commons.math3.exception.MathIllegalArgumentException;
import org.apache.commons.math3.stat.StatUtils;
import org.apache.commons.math3.stat.correlation.PearsonsCorrelation;
import org.apache.commons.math3.stat.correlation.SpearmansCorrelation;
import org.apache.commons.math3.stat.descriptive.rank.Percentile;
import org.apache.commons.math3.stat.inference.TTest;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class JsMathHelpers {

    static final int MAX_SAMPLES = 100_000;
    static final int MAX_PERCENTILES = 101;

    private static final String REGRESSION = "safety.math.linearRegression";
    private static final String CORRELATION = "safety.math.correlation";
    private static final String PERCENTILES = "safety.math.percentiles";
    private static final String T_TEST = "safety.math.tTest";

    private JsMathHelpers() {}

    static ProxyObject proxy() {
        Map<String, Object> math = new LinkedHashMap<>();
        math.put("linearRegression", (ProxyExecutable) JsMathHelpers::linearRegression);
        math.put("correlation", (ProxyExecutable) JsMathHelpers::correlation);
        math.put("percentiles", (ProxyExecutable) JsMathHelpers::percentiles);
        math.put("tTest", (ProxyExecutable) JsMathHelpers::tTest);
        return ProxyObject.fromMap(math);
    }

    static Object linearRegression(Value[] args) {
        double[] xs = HostHelperSupport.requireNumbers(args, 0, REGRESSION, "xs", 2, MAX_SAMPLES);
        double[] ys = HostHelperSupport.requireNumbers(args, 1, REGRESSION, "ys", 2, MAX_SAMPLES);
        requireSameLength(xs, ys, REGRESSION);
        SimpleRegression regression = new SimpleRegression(true);
        for (int i = 0; i < xs.length; i++) regression.addData(xs[i], ys[i]);
        if (Double.isNaN(regression.getSlope())) {
            throw HostHelperSupport.invalid(REGRESSION, "constant-xs", "xs must not all be equal");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("n", xs.length);
        result.put("slope", finite(regression.getSlope()));
        result.put("intercept", finite(regression.getIntercept()));
        result.put("r", finite(regression.getR()));
        result.put("rSquared", finite(regression.getRSquare()));
        result.put("slopeStdErr", finite(regression.getSlopeStdErr()));
        result.put("interceptStdErr", finite(regression.getInterceptStdErr()));
        result.put("slopePValue", finite(xs.length > 2 ? regression.getSignificance() : Double.NaN));
        return HostHelperSupport.toGuest(result);
    }

    static Object correlation(Value[] args) {
        double[] xs = HostHelperSupport.requireNumbers(args, 0, CORRELATION, "xs", 3, MAX_SAMPLES);
        double[] ys = HostHelperSupport.requireNumbers(args, 1, CORRELATION, "ys", 3, MAX_SAMPLES);
        requireSameLength(xs, ys, CORRELATION);
        String method = HostHelperSupport.present(args, 2) ? HostHelperSupport.asText(args[2]) : "pearson";
        double coefficient = switch (method) {
            case "pearson" -> new PearsonsCorrelation().correlation(xs, ys);
            case "spearman" -> new SpearmansCorrelation().correlation(xs, ys);
            default -> throw HostHelperSupport.invalid(CORRELATION, "unsupported-method",
                    "method must be pearson or spearman");
        };
        if (Double.isNaN(coefficient)) {
            throw HostHelperSupport.invalid(CORRELATION, "constant-input", "xs and ys must each vary");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("method", method);
        result.put("n", xs.length);
        result.put("coefficient", coefficient);
        result.put("pValue", correlationPValue(coefficient, xs.length));
        return HostHelperSupport.toGuest(result);
    }

    static Object percentiles(Value[] args) {
        double[] values = HostHelperSupport.requireNumbers(args, 0, PERCENTILES, "values", 1, MAX_SAMPLES);
        double[] ranks = HostHelperSupport.present(args, 1)
                ? HostHelperSupport.numbers(args[1], PERCENTILES, "ps", 1, MAX_PERCENTILES)
                : new double[] {25, 50, 75};
        Percentile estimator = new Percentile().withEstimationType(Percentile.EstimationType.R_7);
        estimator.setData(values);
        double min = StatUtils.min(values);
        List<Object> rows = new ArrayList<>();
        for (double rank : ranks) {
            if (rank < 0 || rank > 100) {
                throw HostHelperSupport.invalid(PERCENTILES, "percentile-out-of-range", "ps must be between 0 and 100");
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("p", rank);
            row.put("value", rank == 0 ? min : estimator.evaluate(rank));
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("n", values.length);
        result.put("method", "linear interpolation (R-7)");
        result.put("min", min);
        result.put("max", StatUtils.max(values));
        result.put("percentiles", rows);
        return HostHelperSupport.toGuest(result);
    }

    static Object tTest(Value[] args) {
        double[] sampleA = HostHelperSupport.requireNumbers(args, 0, T_TEST, "sampleA", 2, MAX_SAMPLES);
        Value second = HostHelperSupport.requireArgument(args, 1, T_TEST, "sampleBOrMu");
        boolean paired = HostHelperSupport.optionBoolean(HostHelperSupport.options(args, 2), "paired", false);
        Map<String, Object> result;
        try {
            if (second.isNumber()) {
                result = oneSample(sampleA, second.asDouble());
            } else if (paired) {
                result = pairedSamples(sampleA, HostHelperSupport.numbers(second, T_TEST, "sampleB", 2, MAX_SAMPLES));
            } else {
                result = welch(sampleA, HostHelperSupport.numbers(second, T_TEST, "sampleB", 2, MAX_SAMPLES));
            }
        } catch (MathIllegalArgumentException e) {
            throw HostHelperSupport.invalid(T_TEST, "invalid-samples",
                    "samples could not be tested: " + e.getMessage());
        }
        if (result.get("t") == null) {
            throw HostHelperSupport.invalid(T_TEST, "zero-variance", "samples must not have zero variance");
        }
        return HostHelperSupport.toGuest(result);
    }

    private static Map<String, Object> oneSample(double[] sample, double mu) {
        TTest test = new TTest();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("test", "one-sample");
        result.put("t", finite(test.t(mu, sample)));
        result.put("df", sample.length - 1);
        result.put("pValue", finite(test.tTest(mu, sample)));
        result.put("meanA", StatUtils.mean(sample));
        result.put("mu", mu);
        result.put("nA", sample.length);
        return result;
    }

    private static Map<String, Object> pairedSamples(double[] sampleA, double[] sampleB) {
        requireSameLength(sampleA, sampleB, T_TEST);
        TTest test = new TTest();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("test", "paired");
        result.put("t", finite(test.pairedT(sampleA, sampleB)));
        result.put("df", sampleA.length - 1);
        result.put("pValue", finite(test.pairedTTest(sampleA, sampleB)));
        result.put("meanA", StatUtils.mean(sampleA));
        result.put("meanB", StatUtils.mean(sampleB));
        result.put("meanDifference", StatUtils.meanDifference(sampleA, sampleB));
        result.put("nA", sampleA.length);
        result.put("nB", sampleB.length);
        return result;
    }

    private static Map<String, Object> welch(double[] sampleA, double[] sampleB) {
        TTest test = new TTest();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("test", "welch");
        result.put("t", finite(test.t(sampleA, sampleB)));
        result.put("df", finite(welchDegreesOfFreedom(sampleA, sampleB)));
        result.put("pValue", finite(test.tTest(sampleA, sampleB)));
        result.put("meanA", StatUtils.mean(sampleA));
        result.put("meanB", StatUtils.mean(sampleB));
        result.put("nA", sampleA.length);
        result.put("nB", sampleB.length);
        return result;
    }

    private static double welchDegreesOfFreedom(double[] sampleA, double[] sampleB) {
        double termA = StatUtils.variance(sampleA) / sampleA.length;
        double termB = StatUtils.variance(sampleB) / sampleB.length;
        double numerator = (termA + termB) * (termA + termB);
        double denominator = termA * termA / (sampleA.length - 1) + termB * termB / (sampleB.length - 1);
        return numerator / denominator;
    }

    private static Double correlationPValue(double coefficient, int size) {
        if (Math.abs(coefficient) >= 1.0) return 0.0;
        int degrees = size - 2;
        double statistic = coefficient * Math.sqrt(degrees / (1 - coefficient * coefficient));
        double tail = new TDistribution(degrees).cumulativeProbability(-Math.abs(statistic));
        return finite(2 * tail);
    }

    private static void requireSameLength(double[] first, double[] second, String helper) {
        if (first.length != second.length) {
            throw HostHelperSupport.invalid(helper, "length-mismatch", "both arrays must have the same length");
        }
    }

    private static Double finite(double value) {
        return Double.isFinite(value) ? value : null;
    }
}
