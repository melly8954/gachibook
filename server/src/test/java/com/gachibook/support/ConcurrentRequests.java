package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

/** 두 요청의 겹침을 재현하는 도구 */
public final class ConcurrentRequests {

    private static final long TIMEOUT_SECONDS = 20;

    private ConcurrentRequests() {
    }

    @FunctionalInterface
    public interface Sql {

        void run(Connection connection) throws SQLException;

        static Sql of(String statement) {
            return connection -> {
                try (Statement s = connection.createStatement()) {
                    s.execute(statement);
                }
            };
        }
    }

    /**
     * 다른 사용자가 저장하고 아직 커밋하지 않은 사이에 요청을 보낸 상황
     *
     * <p>요청이 DB에서 기다리기 시작한 것을 확인한 뒤 커밋하므로 실행 속도에 기대지 않는다.
     *
     * @param first 다른 사용자의 저장
     * @param whileWaiting 요청이 기다리는 동안 다른 사용자가 더 하는 일
     */
    public static <T> T duringUncommitted(DataSource dataSource, Sql first, Sql whileWaiting, Callable<T> request)
            throws Exception {
        try (ExecutorService executor = Executors.newSingleThreadExecutor();
                Connection other = dataSource.getConnection()) {
            other.setAutoCommit(false);
            try {
                first.run(other);
                Future<T> response = executor.submit(request);
                waitUntilBlocked(dataSource, backendPid(other), response);
                whileWaiting.run(other);
                other.commit();
                return response.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (Throwable e) {
                // 기다리는 요청이 남으면 executor가 닫히지 않음
                other.rollback();
                throw e;
            }
        }
    }

    public static <T> T duringUncommitted(DataSource dataSource, Sql first, Callable<T> request) throws Exception {
        return duringUncommitted(dataSource, first, connection -> { }, request);
    }

    /** 여러 요청을 같은 순간에 보내기 */
    public static <T> List<T> together(List<Callable<T>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<T>> futures = requests.stream().map(request -> executor.submit(() -> {
                start.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                return request.call();
            })).toList();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private static void waitUntilBlocked(DataSource dataSource, int blockerPid, Future<?> response) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT_SECONDS).toNanos();
        try (Connection monitor = dataSource.getConnection();
                PreparedStatement query = monitor.prepareStatement(
                        "select count(*) from pg_stat_activity where ? = any(pg_blocking_pids(pid))")) {
            query.setInt(1, blockerPid);
            while (count(query) == 0) {
                assertThat(response.isDone()).as("요청이 다른 사용자의 저장을 기다리지 않고 끝남").isFalse();
                assertThat(System.nanoTime()).as("요청이 DB에서 기다리지 않음").isLessThan(deadline);
                Thread.sleep(10);
            }
        }
    }

    private static int count(PreparedStatement query) throws SQLException {
        try (ResultSet result = query.executeQuery()) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int backendPid(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("select pg_backend_pid()")) {
            return count(query);
        }
    }
}
