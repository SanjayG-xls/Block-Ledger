package dev.sanjay.blockledger.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.*;

public final class Profile {
    public int version = 1;
    public boolean imported;
    public String date = "";
    public List<String> daily = new ArrayList<>();
    public Map<String, Long> dailyPrevious = new HashMap<>();
    public Map<String, Long> dailyProgress = new HashMap<>();
    public Set<String> earned = new HashSet<>();
    public Set<String> completedToday = new HashSet<>();
    public Set<String> favorites = new HashSet<>();
    public Map<String, Map<String, Long>> history = new TreeMap<>();
    public String pinned = "";
    public String equipped = "";
    public boolean notifications = true;
    public boolean sound = true;
    public int interval = 60;
    public int corner;
    public Map<String, Long> localCounters = new HashMap<>();
    public Set<String> discoveredBiomes = new HashSet<>();
    public String defaultBlockFilter = "All";

    public static String hash(String identity) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(identity.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public void syncDay(String profile, LocalDate today, Counters.Snapshot current, List<Mission> missions) {
        if (!today.toString().equals(date)) {
            date = today.toString();
            var pool = new ArrayList<>(missions.stream().filter(m -> m.scope() == Mission.Scope.DAILY)
                .map(Mission::id).sorted().toList());
            long seed = Long.parseUnsignedLong(hash(profile + "/" + date).substring(0, 16), 16);
            Collections.shuffle(pool, new Random(seed));
            daily = new ArrayList<>(pool.subList(0, Math.min(3, pool.size())));
            completedToday.clear();
            dailyProgress = new HashMap<>();
        } else {
            dailyProgress = Counters.advance(new Counters.Snapshot(dailyPrevious), current,
                new Counters.Snapshot(dailyProgress)).values();
        }
        dailyPrevious = current.values();
        history.put(today.toString(), current.values());
        history.keySet().removeIf(day -> day.compareTo(today.minusDays(29).toString()) < 0
            || day.compareTo(today.toString()) > 0);
    }
}
