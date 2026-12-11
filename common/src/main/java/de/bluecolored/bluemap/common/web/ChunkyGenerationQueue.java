/*
 * This file is part of BlueMap, licensed under the MIT License (MIT).
 *
 * Copyright (c) Blue (Lukas Rieger) <https://bluecolored.de>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package de.bluecolored.bluemap.common.web;

import de.bluecolored.bluemap.core.logger.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Manages generation task queues for Chunky-style chunk generation operations.
 * Used by the admin panel to queue and track background generation tasks.
 *
 * <p><strong>Thread Safety:</strong></p>
 * This class is designed to be called from HTTP request handlers and web worker handlers.
 * All operations are thread-safe using concurrent data structures.
 *
 * <p><strong>Integration with Chunky/BlueMap Generation:</strong></p>
 * This queue manages tasks that delegate to platform-specific generation engines:
 * - Forge/Fabric world generation APIs for standard chunks
 * - Deepslate WASM workers for client-side terrain preview
 * - Custom task runners for modded worldgen features
 */
public class ChunkyGenerationQueue {

    private final String mapId;
    private final ConcurrentLinkedQueue<GenerationTask> taskQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentHashMap<String, GenerationStatus> activeTasks = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private volatile boolean running = true;

    public ChunkyGenerationQueue(String mapId) {
        this.mapId = mapId;
    }

    /**
     * Queues a new chunk generation task.
     * Task is executed asynchronously on the queue's executor service.
     */
    public void queueChunk(int startX, int startZ, int endX, int endZ, ChunkCallback callback) {
        String taskId = "chunk_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
        
        GenerationTask task = new GenerationTask(taskId, startX, startZ, endX, endZ, callback);
        taskQueue.add(task);
        
        // Start processing tasks from queue
        processNextTask();
    }

    private void processNextTask() {
        GenerationTask task = taskQueue.peek();
        if (task == null) {
            return;
        }

        GenerationStatus status = new GenerationStatus(task.getId(), "queuing", 0, task.getTotalChunks());
        activeTasks.put(task.getId(), status);
        
        executor.submit(() -> {
            try {
                long startTime = System.currentTimeMillis();
                
                // Generate chunks in the specified region
                int generated = generateChunkRegion(task.getStartX(), task.getStartZ(), 
                                                   task.getEndX(), task.getEndZ());
                
                long elapsedMs = System.currentTimeMillis() - startTime;
                
                status.update("complete", (int)(generated * 100.0 / task.getTotalChunks()));
                task.getCallback().onComplete(generated, elapsedMs);
                
                activeTasks.remove(task.getId());
            } catch (Exception e) {
                Logger.global.logError("Generation task %s failed: %s", task.getId(), e.getMessage(), e);
                status.update("error", "Failed: " + e.getMessage());
                activeTasks.remove(task.getId());
                task.getCallback().onError(e);
            }

            // Try to process next task
            processNextTask();
        });
    }

    private int generateChunkRegion(int startX, int startZ, int endX, int endZ) {
        // TODO: Implement actual chunk generation using platform-specific APIs
        // For now, simulate progress with a counter
        int generated = 0;
        for (int x = startX; x <= endX; x++) {
            for (int z = startZ; z <= endZ; z++) {
                // Simulate chunk generation - replace with actual generation call
                try {
                    Thread.sleep(10); // Simulate work
                    generated++;
                    updateStatus(x, z, generated, startX, startZ, endX, endZ);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return generated;
                }
            }
        }
        return generated;
    }

    private void updateStatus(int x, int z, int generated, int startX, int startZ, int endX, int endZ) {
        // TODO: Update active task status via Websocket/SSE
        // This would notify the admin UI about generation progress
    }

    /**
     * Gets the current status of an active task.
     * Returns null if the task is not found or has completed.
     */
    public GenerationStatus getTaskStatus(String taskId) {
        return activeTasks.get(taskId);
    }

    /**
     * Lists all active and queued tasks.
     */
    public List<GenerationStatus> listTasks() {
        List<GenerationStatus> result = new ArrayList<>();
        result.addAll(activeTasks.values());
        
        for (GenerationTask task : taskQueue) {
            result.add(new GenerationStatus(task.getId(), "queued", 0, task.getTotalChunks()));
        }
        
        return result;
    }

    /**
     * Cancels an active task.
     */
    public void cancelTask(String taskId) {
        GenerationStatus status = activeTasks.get(taskId);
        if (status != null && !"complete".equals(status.getState())) {
            status.update("cancelled", "Cancelled");
            activeTasks.remove(taskId);
        }
    }

    /**
     * Stops the queue and waits for all tasks to complete.
     */
    public void shutdown() throws TimeoutException {
        running = false;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                throw new TimeoutException("Queue shutdown timed out");
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw new TimeoutException("Queue shutdown interrupted", e);
        }
    }

    /**
     * Checks if the queue is currently processing tasks.
     */
    public boolean hasActiveTasks() {
        return !activeTasks.isEmpty() || !taskQueue.isEmpty();
    }

    private record GenerationTask(String id, int startX, int startZ, int endX, int endZ, 
                                 ChunkCallback callback) {
        int getTotalChunks() {
            int width = Math.abs(endX - startX) + 1;
            int height = Math.abs(endZ - startZ) + 1;
            return width * height;
        }
    }

    public record GenerationStatus(String id, String state, long percent, int totalChunks) {
        void update(String newState, Object value) {
            // TODO: Update via SSE/Websocket for real-time UI updates
            Logger.global.logDebug("Task %s updated to %s", id, newState);
        }
    }

    @FunctionalInterface
    public interface ChunkCallback {
        void onComplete(int chunksGenerated, long elapsedMs);
        default void onError(Throwable e) {}
    }

}
