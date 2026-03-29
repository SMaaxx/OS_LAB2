import java.util.concurrent.*;
import java.util.Arrays;
import java.util.Random;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.IOException;

public class Lab2 {

    // =============================================================================
    // Внутренний класс для параллельного умножения матрицы
    // Каждый поток обрабатывает свой блок строк результирующей матрицы
    // =============================================================================
    static class MatrixMultiplier implements Runnable {
        double[][] A, B, C;  // A и B - исходные матрицы, C - результат
        int startRow, endRow;  // диапазон строк для этого потока

        MatrixMultiplier(double[][] A, double[][] B, double[][] C, int start, int end) {
            this.A = A;
            this.B = B;
            this.C = C;
            this.startRow = start;
            this.endRow = end;
        }

        // Основной код, выполняемый каждым потоком
        // Умножение: C[i][j] = sum(A[i][k] * B[k][j])
        public void run() {
            for (int i = startRow; i < endRow; i++) {           // строки матрицы C
                for (int j = 0; j < A[0].length; j++) {        // столбцы матрицы C
                    for (int k = 0; k < B.length; k++) {       // суммирование
                        C[i][j] += A[i][k] * B[k][j];
                    }
                }
            }
        }
    }

    // =============================================================================
    // Генерация случайной матрицы размером n x n
    // Элементы: случайные числа от -10 до 10
    // =============================================================================
    public static double[][] generateMatrix(int n) {
        Random rand = new Random();
        double[][] mat = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                // nextDouble() * 20 - 10 дает диапазон [-10, 10)
                mat[i][j] = rand.nextDouble() * 20 - 10;
        return mat;
    }

    // =============================================================================
    // Параллельное умножение матриц с использованием n потоков
    // Стратегия: разбиение по строкам (каждый поток -> свой блок строк)
    // =============================================================================
    public static double[][] multiplyParallel(double[][] A, double[][] B, int threads) throws Exception {
        int n = A.length;
        double[][] C = new double[n][n];  // результирующая матрица

        // Создаем пул потоков фиксированного размера
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        
        // Размер блока строк для каждого потока
        // Пример: для n=1024 и threads=4 -> blockSize=256
        int blockSize = Math.max(1, n / threads);

        // Запускаем задачи для каждого потока
        for (int t = 0; t < threads; t++) {
            int start = t * blockSize;                        // начало блока
            int end = Math.min(n, start + blockSize);          // конец блока
            executor.submit(new MatrixMultiplier(A, B, C, start, end));
        }

        // Завершаем пул и ждем окончания всех задач (до 1 минуты)
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);
        return C;
    }

    // =============================================================================
    // Вывод матрицы в файл
    // Каждая строка матрицы - отдельная строка в файле
    // =============================================================================
    public static void printMatrixToFile(double[][] matrix, PrintWriter pw) {
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix[i].length; j++) {
                // Формат: число с 6 знаками после запятой
                pw.printf("% .6f", matrix[i][j]);
                if (j < matrix[i].length - 1) pw.print(" ");
            }
            pw.println();
        }
    }

    // =============================================================================
    // Серия замеров производительности для разного количества потоков
    // Для каждой конфигурации: 10 замеров, отбрасываем мин/макс, усредняем 8
    // =============================================================================
    public static void runBenchmarkSeries(int n, PrintWriter pw) {
        // Количество потоков для тестирования
        int[] threads = {1, 2, 4, 8, 16, 32};

        // Заголовок для CSV (совместимость с Excel/Google Sheets)
        pw.println("N,Threads,Time");
        pw.flush();

        // Генерируем матрицы ОДИН раз (не включаем в замеры)
        double[][] A = generateMatrix(n);
        double[][] B = generateMatrix(n);
        double[][] result = null;

        // Тестируем каждое количество потоков
        for (int t : threads) {
            double[] times = new double[10];  // 10 замеров для усреднения

            // 10 прогонов умножения
            for (int run = 0; run < 10; run++) {
                long start = System.nanoTime();
                try {
                    result = multiplyParallel(A, B, t);
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                    return;
                }
                long end = System.nanoTime();
                times[run] = (end - start) / 1e9;  // переводим в секунды
            }

            // Сортируем времена и усредняем (отбрасываем мин и макс)
            Arrays.sort(times);
            double avg = 0;
            for (int i = 1; i < 9; i++) avg += times[i];
            avg /= 8;

            // Выводим результат в CSV формате
            pw.printf("%d,%d,%.4f\n", n, t, avg);
            pw.flush();
        }

        // Выводим итоговую матрицу в файл (разделитель + сама матрица)
        pw.println();
        pw.println("=".repeat(50));
        pw.println("RESULT MATRIX (" + n + "x" + n + ")");
        pw.println("=".repeat(50));
        printMatrixToFile(result, pw);
        pw.flush();
    }

    // =============================================================================
    // Точка входа в программу
    // Аргумент: размер матрицы N (NxN)
    // =============================================================================
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java Lab2 <size>");
            return;
        }

        int n = Integer.parseInt(args[0]);
        // Имя файла с результатами
        String filename = "result_threads_" + n + ".txt";

        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            runBenchmarkSeries(n, pw);
            System.out.println("Results saved to: " + filename);
        } catch (IOException e) {
            System.err.println("Error writing file: " + e.getMessage());
        }
    }
}
