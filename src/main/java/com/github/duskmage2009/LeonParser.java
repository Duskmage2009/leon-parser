package com.github.duskmage2009;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

public class LeonParser {
    private static final String API_BASE = "https://leon.bet/api-2/betline";
    private static final int MAX_THREADS = 3;
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36";

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private final Semaphore semaphore = new Semaphore(MAX_THREADS);
    private final DateTimeFormatter dateFormat = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);

    public void parse() {
        System.out.println(">>> STARTING PARSER... <<<\n");

        Map<String, String> sports = new LinkedHashMap<>();
        sports.put("Football", "soccer");
        sports.put("Tennis", "tennis");
        sports.put("Ice Hockey", "ice-hockey");
        sports.put("Basketball", "basketball");

        List<CompletableFuture<Void>> tasks = new ArrayList<>();
        sports.forEach((name, id) -> tasks.add(processSport(name, id)));

        CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0])).join();
        System.out.println("\n>>> ALL DONE <<<");
    }

    private CompletableFuture<Void> processSport(String sportName, String sportId) {
        return CompletableFuture.runAsync(() -> {
            try {
                semaphore.acquire();

                String url = API_BASE + "/events/all?ctag=en-US&family=" + sportId + "&flags=reg,urlv2,mm2,rrc,nodup";

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("User-Agent", UA)
                        .header("Accept", "application/json")
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .header("Referer", "https://leon.bet/")
                        .GET().build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.err.println("[-] " + sportName + ": HTTP " + response.statusCode());
                    semaphore.release();
                    return;
                }

                String body = response.body();
                if (body == null || body.length() < 50) {
                    System.err.println("[-] " + sportName + ": Empty response. CHECK YOUR VPN!");
                    semaphore.release();
                    return;
                }

                semaphore.release();

                JsonObject root = JsonParser.parseString(body).getAsJsonObject();
                processResponse(sportName, root);

            } catch (InterruptedException e) {
                semaphore.release();
                Thread.currentThread().interrupt();
                System.err.println("Error in " + sportName + ": " + e.getMessage());
            } catch (Exception e) {
                semaphore.release();
                System.err.println("Error in " + sportName + ": " + e.getMessage());
            }
        });
    }

    private void processResponse(String sportName, JsonObject root) {
        try {
            if (!root.has("events") || !root.get("events").isJsonArray()) {
                System.err.println("[-] " + sportName + ": No events found");
                return;
            }

            JsonArray events = root.getAsJsonArray("events");

            Map<String, List<JsonObject>> eventsByLeague = new java.util.LinkedHashMap<>();

            for (JsonElement eventEl : events) {
                JsonObject event = eventEl.getAsJsonObject();

                String leagueName = "Unknown League";
                if (event.has("league") && event.get("league").isJsonObject()) {
                    JsonObject league = event.getAsJsonObject("league");
                    if (league.has("name")) {
                        leagueName = league.get("name").getAsString();
                    }
                }

                eventsByLeague.computeIfAbsent(leagueName, k -> new java.util.ArrayList<>()).add(event);
            }

            int processedLeagues = 0;
            for (Map.Entry<String, List<JsonObject>> entry : eventsByLeague.entrySet()) {
                if (processedLeagues >= 5) break;

                String leagueName = entry.getKey();
                List<JsonObject> leagueEvents = entry.getValue();

                int eventsToProcess = Math.min(2, leagueEvents.size());

                for (int i = 0; i < eventsToProcess; i++) {
                    fetchAndPrintEvent(sportName, leagueName, leagueEvents.get(i));
                }

                processedLeagues++;
            }

        } catch (Exception e) {
            System.err.println("Error processing " + sportName + ": " + e.getMessage());
        }
    }

    private void fetchAndPrintEvent(String sport, String league, JsonObject event) {
        try {
            long eventId = event.get("id").getAsLong();

            String url = API_BASE + "/event/all?eventId=" + eventId + "&ctag=en-US&flags=reg,urlv2";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", UA)
                    .header("Accept", "application/json")
                    .header("Referer", "https://leon.bet/")
                    .GET().build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonObject fullEvent = JsonParser.parseString(response.body()).getAsJsonObject();
                printResult(sport, league, event, fullEvent);
            }

        } catch (Exception e) {
        }
    }

    private synchronized void printResult(String sport, String league, JsonObject event, JsonObject fullEvent) {
        try {
            String eventName = event.get("name").getAsString();
            long eventId = event.get("id").getAsLong();

            String kickoffTime = "";
            if (event.has("kickoff")) {
                long kickoff = event.get("kickoff").getAsLong();
                kickoffTime = dateFormat.format(Instant.ofEpochMilli(kickoff));
            }

            System.out.println(sport + ", " + league);
            System.out.println(eventName + ", " + kickoffTime + " UTC, " + eventId);

            if (fullEvent.has("markets") && fullEvent.get("markets").isJsonArray()) {
                JsonArray markets = fullEvent.getAsJsonArray("markets");

                for (JsonElement marketEl : markets) {
                    JsonObject market = marketEl.getAsJsonObject();

                    String marketName = market.get("name").getAsString();
                    System.out.println(marketName);

                    if (market.has("runners") && market.get("runners").isJsonArray()) {
                        JsonArray runners = market.getAsJsonArray("runners");

                        for (JsonElement runnerEl : runners) {
                            JsonObject runner = runnerEl.getAsJsonObject();

                            String outcomeName = runner.get("name").getAsString();
                            double price = runner.has("price") ? runner.get("price").getAsDouble() : 0.0;
                            long runnerId = runner.get("id").getAsLong();

                            System.out.printf("  %s, %.2f, %d%n", outcomeName, price, runnerId);
                        }
                    }
                }
            }

            System.out.println();

        } catch (Exception e) {
        }
    }

    public static void main(String[] args) {
        new LeonParser().parse();
    }
}