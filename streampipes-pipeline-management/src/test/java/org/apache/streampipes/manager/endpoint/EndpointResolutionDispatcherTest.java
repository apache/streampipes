/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package org.apache.streampipes.manager.endpoint;

import org.apache.streampipes.manager.event.AdapterDeletedEvent;
import org.apache.streampipes.manager.event.AdapterSavedEvent;
import org.apache.streampipes.manager.event.PipelineDeletedEvent;
import org.apache.streampipes.manager.event.PipelineSavedEvent;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class EndpointResolutionDispatcherTest {

  @Test
  void shouldMergeQueuedRequestsForTheSameResource() {
    var manager = mock(EndpointResolutionManager.class);
    var executor = new ManualExecutor();
    var dispatcher = new EndpointResolutionDispatcher(manager, executor);

    dispatcher.onAdapterSaved(new AdapterSavedEvent("adapter-1"));
    dispatcher.onAdapterSaved(new AdapterSavedEvent("adapter-1"));
    dispatcher.onPipelineSaved(new PipelineSavedEvent("pipeline-1"));
    assertEquals(2, executor.tasks.size());

    executor.runAll();
    verify(manager, times(1)).resolveAdapter("adapter-1", false);
    verify(manager, times(1)).resolvePipelineSinks("pipeline-1", false);

    dispatcher.adapterChanged("adapter-1");
    executor.runAll();
    verify(manager, times(2)).resolveAdapter("adapter-1", false);
  }

  @Test
  void shouldResolveDeletedResourcesSoThatTheirResultsAreRemoved() {
    var manager = mock(EndpointResolutionManager.class);
    var executor = new ManualExecutor();
    var dispatcher = new EndpointResolutionDispatcher(manager, executor);

    dispatcher.onAdapterDeleted(new AdapterDeletedEvent("adapter-1"));
    dispatcher.onPipelineDeleted(new PipelineDeletedEvent("pipeline-1"));
    executor.runAll();

    verify(manager).resolveAdapter("adapter-1", false);
    verify(manager).resolvePipelineSinks("pipeline-1", false);
  }

  @Test
  void shouldRunTheFollowUpAfterEachTaskAlsoAfterAFailure() {
    var manager = mock(EndpointResolutionManager.class);
    doThrow(new IllegalStateException("boom")).when(manager).refreshResource("broken");
    var executor = new ManualExecutor();
    var followUps = new AtomicInteger();
    var dispatcher = new EndpointResolutionDispatcher(manager, executor, followUps::incrementAndGet);

    dispatcher.adapterChanged("adapter-1");
    dispatcher.refresh("broken");
    executor.runAll();

    assertEquals(2, followUps.get());
  }

  @Test
  void shouldResolveUnsupportedResultsAgainOnRequest() {
    var manager = mock(EndpointResolutionManager.class);
    var executor = new ManualExecutor();
    var dispatcher = new EndpointResolutionDispatcher(manager, executor);

    dispatcher.recheckUnsupported();
    dispatcher.recheckUnsupported();
    assertEquals(1, executor.tasks.size(), "requests are merged while one is queued");
    executor.runAll();

    verify(manager).resolveUnsupported();
  }

  @Test
  void shouldKeepWorkingAfterFailingTask() {
    var manager = mock(EndpointResolutionManager.class);
    doThrow(new IllegalStateException("boom")).when(manager).refreshResource("broken");
    var executor = new ManualExecutor();
    var dispatcher = new EndpointResolutionDispatcher(manager, executor);

    dispatcher.refresh("broken");
    executor.runAll();
    dispatcher.refresh("broken");
    dispatcher.refresh("adapter-2");
    executor.runAll();

    verify(manager, times(2)).refreshResource("broken");
    verify(manager, times(1)).refreshResource("adapter-2");
  }

  private static class ManualExecutor extends AbstractExecutorService {

    private final Deque<Runnable> tasks = new ArrayDeque<>();

    void runAll() {
      while (!tasks.isEmpty()) {
        tasks.poll().run();
      }
    }

    @Override
    public void execute(Runnable command) {
      tasks.add(command);
    }

    @Override
    public void shutdown() {
    }

    @Override
    public List<Runnable> shutdownNow() {
      return List.of();
    }

    @Override
    public boolean isShutdown() {
      return false;
    }

    @Override
    public boolean isTerminated() {
      return false;
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) {
      return true;
    }
  }
}
