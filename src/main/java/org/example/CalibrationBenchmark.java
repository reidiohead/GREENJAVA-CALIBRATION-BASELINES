package org.example;

import org.greenjava.api.GreenBenchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public class CalibrationBenchmark {

    // ==========================================
    // THE LABORATORY DATA STATE
    // ==========================================
    private int[] scrambledArray;

    // This runs ONCE before the treadmill starts to prepare the test data
    @Setup(Level.Trial)
    public void setupData() {
        scrambledArray = new int[20_000]; // 20,000 random items
        Random r = new Random(42); // Fixed seed guarantees identical data every run
        for (int i = 0; i < scrambledArray.length; i++) {
            scrambledArray[i] = r.nextInt(100_000);
        }
    }

    // ==========================================
    // 1. TIME/CPU ANCHORS: O(N^2) VS O(N log N)
    // ==========================================

    //@GreenBenchmark(targetSmell = "Hardware_Ceiling_BubbleSort")
    public void simulateBubbleSortSmell(Blackhole bh) {
        int[] data = scrambledArray.clone();
        int n = data.length;

        // Bubble Sort: O(N^2) - Forces maximum CPU utilization and cycle waste
        for (int i = 0; i < n - 1; i++) {
            for (int j = 0; j < n - i - 1; j++) {
                if (data[j] > data[j + 1]) {
                    int temp = data[j];
                    data[j] = data[j + 1];
                    data[j + 1] = temp;
                }
            }
        }
        bh.consume(data);
    }

    // @GreenBenchmark(targetSmell = "Hardware_Floor_QuickSort")
    public void simulateCleanSort(Blackhole bh) {
        int[] data = scrambledArray.clone();

        // Dual-Pivot Quicksort: O(N log N) - Highly optimized native CPU execution
        Arrays.sort(data);
        bh.consume(data);
    }

    // ==========================================
    // 2. MEMORY ANCHORS: TRASH GENERATION VS REUSE
    // ==========================================

    // @GreenBenchmark(targetSmell = "Hardware_Ceiling_MemoryAllocation")
    public void simulateMemorySmell(Blackhole bh) {
        List<String> list = new ArrayList<>();
        // Creating 1 million NEW objects forces massive Heap allocation and GC spikes
        for (long i = 0L; i < 1_000_000L; i++) {
            list.add(new String("Memory Allocation Test " + i));
        }
        bh.consume(list);
    }

    // @GreenBenchmark(targetSmell = "Hardware_Floor_CleanMemory")
    public void simulateCleanMemory(Blackhole bh) {
        List<String> list = new ArrayList<>((int) 1_000_000);
        String reusableString = "Memory Allocation Test";

        // Reusing a single object avoids dumping trash into the Heap
        for (long i = 0L; i < 1_000_000L; i++) {
            list.add(reusableString);
        }
        bh.consume(list);
    }
}
