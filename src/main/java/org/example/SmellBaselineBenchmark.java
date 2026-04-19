package org.example;

import org.greenjava.api.GreenBenchmark;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.concurrent.TimeUnit;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)       // Satisfies Blackburn et al.
@Measurement(iterations = 10, time = 1, timeUnit = TimeUnit.SECONDS) // Satisfies Yi et al.
@Fork(3)                                                             // 3 JVM runs for statistical rigor
public class SmellBaselineBenchmark {

    private DataDTO reusableDto;

    // STATE POISONING: These variables prevent the JIT compiler from Constant Folding
    public int unpredictableLimit;
    public double unpredictableMathSeed;

    @Setup(Level.Trial)
    public void setupData() {
        reusableDto = new DataDTO(1, 2, 3, 4, 5, 6, 7, 8);

        // These look like constants, but because they are initialized at runtime in the @Setup,
        // the JMH framework hides their values from the JIT compiler's optimization engine.
        unpredictableLimit = 1000;
        unpredictableMathSeed = 45.5;
    }

    // ==========================================
    // 1. RESOURCE LEAK (java:S2095)
    // ==========================================

    private static final java.util.List<SimulatedResource> leakTrap = new java.util.ArrayList<>();

    static class SimulatedResource implements AutoCloseable {
        private byte[] dataChunk;

        public SimulatedResource() {
            // 100 KB buffer. Balanced for high-iteration looping.
            dataChunk = new byte[1024 * 100];
        }

        public int doWork() {
            return dataChunk.length;
        }

        @Override
        public void close() {
            dataChunk = null;
        }
    }

    //GreenBenchmark(targetSmell = "java:S2095_ResourceLeak_Dirty", warmupIterations = 5, measurementIterations = 10)
    public void simulateResourceLeak(Blackhole bh) {
        // Back to 5,000 to ensure human-readable decimals!
        for (int i = 0; i < 5000; i++) {
            SimulatedResource res = new SimulatedResource();
            bh.consume(res.doWork());
            leakTrap.add(res);
        }

        // Clears the trap at the end of the batch so your laptop doesn't crash
        leakTrap.clear();
    }

    //GreenBenchmark(targetSmell = "java:S2095_ResourceLeak_Clean", warmupIterations = 5, measurementIterations = 10)
    public void simulateCleanResource(Blackhole bh) {
        // Back to 5,000 so the try-with-resources overhead is measurable!
        for (int i = 0; i < 5000; i++) {
            try (SimulatedResource res = new SimulatedResource()) {
                bh.consume(res.doWork());
            }
        }
    }

    // ==========================================
    // 2. DATA CLUMPS (java:S107)
    // ==========================================

    //GreenBenchmark(targetSmell = "java:S107_DataClump_Dirty")
    public void simulateDataClump(Blackhole bh) {
        int result = processClump(1, 2, 3, 4, 5, 6, 7, 8);
        bh.consume(result);
    }

    @GreenBenchmark(targetSmell = "java:S107_DataClump_Clean")
    public void simulateCleanData(Blackhole bh) {
        int result = processDto(reusableDto);
        bh.consume(result);
    }

    private int processClump(int a, int b, int c, int d, int e, int f, int g, int h) {
        int result = 0;
        for (int i = 0; i < unpredictableLimit; i++) {
            result += (a * b + c * d + e * f + g * h) * (i % 5);
        }
        return result;
    }

    private int processDto(DataDTO dto) {
        int result = 0;
        for (int i = 0; i < unpredictableLimit; i++) {
            result += (dto.a * dto.b + dto.c * dto.d + dto.e * dto.f + dto.g * dto.h) * (i % 5);
        }
        return result;
    }

    // ==========================================
    // 3. DUPLICATE CODE (common-java:DuplicatedBlocks)
    // ==========================================

    // @GreenBenchmark(targetSmell = "common-java:DuplicatedBlocks_Dirty")
    public void simulateDuplicateCode(Blackhole bh) {
        double dynamicSeed = unpredictableMathSeed + (System.nanoTime() % 10);

        double result1 = Math.pow(Math.sin(dynamicSeed), 2) + Math.cos(dynamicSeed);
        double result2 = Math.pow(Math.sin(dynamicSeed), 2) + Math.tan(dynamicSeed);

        bh.consume(result1);
        bh.consume(result2);
    }

    // @GreenBenchmark(targetSmell = "common-java:DuplicatedBlocks_Clean")
    public void simulateCleanCode(Blackhole bh) {
        double dynamicSeed = unpredictableMathSeed + (System.nanoTime() % 10);

        double expensiveCommonLogic = Math.pow(Math.sin(dynamicSeed), 2);
        double result1 = expensiveCommonLogic + Math.cos(dynamicSeed);
        double result2 = expensiveCommonLogic + Math.tan(dynamicSeed);

        bh.consume(result1);
        bh.consume(result2);
    }

    // ==========================================
    // 4. LONG METHOD (java:S138)
    // ==========================================

    // @GreenBenchmark(targetSmell = "java:S138_LongMethod_Dirty")
    public void simulateLongMethod(Blackhole bh) {
        long sum = 0;

        for (int i = 0; i < unpredictableLimit; i++) {
            if (i % 2 == 0) sum += i;
            else sum += i * 2;
        }

        for (int j = 0; j < unpredictableLimit; j++) {
            if (j % 3 == 0) sum += j * 3;
            else sum += j;
        }

        for (int k = 0; k < unpredictableLimit; k++) {
            if (k % 5 == 0) sum += k * 5;
            else sum += k;
        }

        bh.consume(sum);
    }

    // @GreenBenchmark(targetSmell = "java:S138_LongMethod_Clean")
    public void simulateCleanMethod(Blackhole bh) {
        long total = helperOne() + helperTwo() + helperThree();
        bh.consume(total);
    }

    private long helperOne() {
        long sum = 0;
        for (int i = 0; i < unpredictableLimit; i++) {
            if (i % 2 == 0) sum += i;
            else sum += i * 2;
        }
        return sum;
    }

    private long helperTwo() {
        long sum = 0;
        for (int j = 0; j < unpredictableLimit; j++) {
            if (j % 3 == 0) sum += j * 3;
            else sum += j;
        }
        return sum;
    }

    private long helperThree() {
        long sum = 0;
        for (int k = 0; k < unpredictableLimit; k++) {
            if (k % 5 == 0) sum += k * 5;
            else sum += k;
        }
        return sum;
    }

    // ==========================================
    // 5. GOD CLASS (java:S1200)
    // ==========================================

    // @GreenBenchmark(targetSmell = "java:S1200_GodClass_Dirty")
    public void simulateGodClass(Blackhole bh) {
        GodObject monolithic = new GodObject();
        // We pass the entire bloated object into the Blackhole.
        // This physically forces the JVM to keep the massive unused array in Heap memory!
        bh.consume(monolithic);
        bh.consume(monolithic.doMath());
    }

    // @GreenBenchmark(targetSmell = "java:S1200_GodClass_Clean")
    public void simulateCleanClass(Blackhole bh) {
        MathWorker worker = new MathWorker();
        bh.consume(worker);
        bh.consume(worker.doMath());
    }

    // --- Supporting Classes ---
    class GodObject {
        int[] unusedArray = new int[500_000]; // Massive memory bloat
        String unusedConfig = "MonolithicSystemConfigurationString";

        public GodObject() {
            for(int i = 0; i < unusedArray.length; i++) unusedArray[i] = i;
        }

        public int doMath() { return 42 * 42; }
    }

    class MathWorker {
        public int doMath() { return 42 * 42; }
    }

    class DataDTO {
        int a, b, c, d, e, f, g, h;
        public DataDTO(int a, int b, int c, int d, int e, int f, int g, int h) {
            this.a=a; this.b=b; this.c=c; this.d=d; this.e=e; this.f=f; this.g=g; this.h=h;
        }
    }

    // ==========================================
    // CONTROL EXPERIMENT
    // ==========================================

    // @GreenBenchmark(targetSmell = "Baseline_Control")
    public void baselineControl(Blackhole bh) {
        bh.consume(1);
    }
}
