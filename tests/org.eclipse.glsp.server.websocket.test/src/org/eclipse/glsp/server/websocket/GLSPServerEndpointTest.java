/*******************************************************************************
 * Copyright (c) 2026 EclipseSource and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 ******************************************************************************/
package org.eclipse.glsp.server.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

import org.eclipse.glsp.server.actions.ActionMessage;
import org.eclipse.glsp.server.gson.ServerGsonConfigurator;
import org.eclipse.glsp.server.protocol.DisposeClientSessionParameters;
import org.eclipse.glsp.server.protocol.GLSPClient;
import org.eclipse.glsp.server.protocol.GLSPServer;
import org.eclipse.glsp.server.protocol.GLSPServerListener;
import org.eclipse.glsp.server.protocol.InitializeClientSessionParameters;
import org.eclipse.glsp.server.protocol.InitializeParameters;
import org.eclipse.glsp.server.protocol.InitializeResult;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.websocket.jakarta.server.config.JakartaWebSocketServletContainerInitializer;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.component.LifeCycle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.google.inject.Guice;
import com.google.inject.Injector;

import jakarta.websocket.ClientEndpointConfig;
import jakarta.websocket.CloseReason;
import jakarta.websocket.CloseReason.CloseCodes;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
import jakarta.websocket.WebSocketContainer;
import jakarta.websocket.server.ServerEndpointConfig;

/**
 * Runs the {@link GLSPServerEndpoint} in an embedded Jetty server and connects to it with a real WebSocket client, so
 * the tests cover the origin check at the handshake and the connection token check when the session opens.
 */
@SuppressWarnings({ "checkstyle:IllegalThrows", "checkstyle:VisibilityModifier" })
public class GLSPServerEndpointTest {
   private static final long TIMEOUT_SECONDS = 5;
   private static final String TOKEN = "f3b1c2d4-connection-token";
   private static final String CLIENT_APPLICATION_ID = "client-app";
   private static final String LOCAL_ORIGIN = "http://localhost:4242";

   private Server server;
   private WebSocketContainer clientContainer;
   private URI endpointUri;
   private StubGLSPServer glspServer;

   @AfterEach
   void tearDown() throws Exception {
      if (clientContainer != null) {
         LifeCycle.stop(clientContainer);
      }
      if (server != null) {
         server.stop();
      }
   }

   @Test
   void validTokenConnects() throws Exception {
      startServer(() -> Optional.of(TOKEN));
      TestClient client = connect(LOCAL_ORIGIN, TOKEN);

      client.send(initializeRequest(1));

      assertResponse(client, 1);
      assertTrue(glspServer.connected.get());
      assertEquals(CLIENT_APPLICATION_ID, glspServer.applicationId);
   }

   @Test
   void wrongTokenClosesSession() throws Exception {
      startServer(() -> Optional.of(TOKEN));
      assertRejected(connect(LOCAL_ORIGIN, "wrong-token"));
   }

   @Test
   void missingTokenClosesSession() throws Exception {
      startServer(() -> Optional.of(TOKEN));
      assertRejected(connect(LOCAL_ORIGIN, null));
   }

   @Test
   void repeatedTokenParameterClosesSession() throws Exception {
      startServer(() -> Optional.of(TOKEN));
      endpointUri = URI.create(endpointUri + "?token=wrong&token=" + TOKEN);
      assertRejected(connect(LOCAL_ORIGIN, null));
   }

   @Test
   void unboundTokenProviderAcceptsClientsWithoutToken() throws Exception {
      assumeTrue(System.getenv(ConnectionTokenProvider.ENVIRONMENT_VARIABLE) == null,
         "An unbound provider falls back to the environment variable");
      startServer(null);
      TestClient client = connect(LOCAL_ORIGIN, null);

      client.send(initializeRequest(1));

      assertResponse(client, 1);
   }

   @Test
   void emptyConnectionTokenAcceptsClientsWithoutToken() throws Exception {
      startServer(Optional::empty);
      TestClient client = connect(LOCAL_ORIGIN, null);

      client.send(initializeRequest(1));

      assertResponse(client, 1);
   }

   @Test
   void blankConnectionTokenAcceptsClientsWithoutToken() throws Exception {
      startServer(() -> Optional.of(" "));
      TestClient client = connect(LOCAL_ORIGIN, null);

      client.send(initializeRequest(1));

      assertResponse(client, 1);
   }

   @Test
   void tokenProviderSetOnTheEndpointReplacesTheInjectedOne() throws Exception {
      startServer(Optional::empty, injector -> new GLSPConfigurator(injector) {
         @Override
         public <T> T getEndpointInstance(final Class<T> endpointClass) throws InstantiationException {
            T endpoint = super.getEndpointInstance(endpointClass);
            ((GLSPServerEndpoint) endpoint).setConnectionTokenProvider(() -> Optional.of(TOKEN));
            return endpoint;
         }
      });

      assertRejected(connect(LOCAL_ORIGIN, null));
      TestClient client = connect(LOCAL_ORIGIN, TOKEN);
      client.send(initializeRequest(1));
      assertResponse(client, 1);
   }

   @Test
   void connectedClientShutsDownServerOnClose() throws Exception {
      startServer(() -> Optional.of(TOKEN));
      TestClient client = connect(LOCAL_ORIGIN, TOKEN);
      client.send(initializeRequest(1));
      assertResponse(client, 1);

      client.close();

      assertTrue(glspServer.shutDownCalled.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
   }

   @Test
   void missingOriginConnects() throws Exception {
      startServer(Optional::empty);
      TestClient client = connect(null, null);

      client.send(initializeRequest(1));

      assertResponse(client, 1);
   }

   @Test
   void foreignOriginIsRejectedAtHandshake() throws Exception {
      startServer(Optional::empty);

      assertThrows(IOException.class, () -> connect("https://evil.example", null));
   }

   @Test
   void opaqueNullOriginIsRejectedAtHandshake() throws Exception {
      startServer(Optional::empty);

      assertThrows(IOException.class, () -> connect("null", null));
   }

   private void startServer(final ConnectionTokenProvider tokenProvider) throws Exception {
      startServer(tokenProvider, GLSPConfigurator::new);
   }

   private void startServer(final ConnectionTokenProvider tokenProvider,
      final Function<Supplier<Injector>, GLSPConfigurator> configuratorFactory) throws Exception {
      glspServer = new StubGLSPServer();
      Injector injector = Guice.createInjector(binder -> {
         binder.bind(GLSPServer.class).toInstance(glspServer);
         binder.bind(ServerGsonConfigurator.class).toInstance(builder -> builder);
         if (tokenProvider != null) {
            binder.bind(ConnectionTokenProvider.class).toInstance(tokenProvider);
         }
      });

      server = new Server(new InetSocketAddress("localhost", 0));
      ServletContextHandler context = new ServletContextHandler();
      context.setContextPath("/");
      JakartaWebSocketServletContainerInitializer.configure(context, (servletContext, container) -> container
         .addEndpoint(ServerEndpointConfig.Builder.create(TestEndpoint.class, "/glsp")
            .configurator(configuratorFactory.apply(() -> injector))
            .build()));
      server.setHandler(context);
      server.start();

      int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
      endpointUri = URI.create("ws://localhost:" + port + "/glsp");
   }

   private TestClient connect(final String origin, final String token) throws Exception {
      if (clientContainer == null) {
         clientContainer = ContainerProvider.getWebSocketContainer();
      }
      ClientEndpointConfig config = ClientEndpointConfig.Builder.create()
         .configurator(new ClientEndpointConfig.Configurator() {
            @Override
            public void beforeRequest(final Map<String, List<String>> headers) {
               if (origin != null) {
                  headers.put("Origin", List.of(origin));
               }
            }
         })
         .build();
      TestClient client = new TestClient();
      URI uri = token != null ? URI.create(endpointUri + "?token=" + token) : endpointUri;
      clientContainer.connectToServer(client, config, uri);
      return client;
   }

   private static String initializeRequest(final int id) {
      return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"initialize\",\"params\":"
         + "{\"applicationId\":\"" + CLIENT_APPLICATION_ID + "\",\"protocolVersion\":\"1.0.0\"}}";
   }

   private static void assertResponse(final TestClient client, final int id) throws InterruptedException {
      String response = client.messages.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
      assertNotNull(response, "No response to request " + id);
      assertTrue(response.contains("\"id\":" + id), response);
   }

   private void assertRejected(final TestClient client) throws Exception {
      CloseReason reason = client.closed.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
      assertEquals(CloseCodes.VIOLATED_POLICY, reason.getCloseCode());
      assertTrue(client.messages.isEmpty(), "Unexpected messages: " + client.messages);
      assertFalse(glspServer.connected.get());
      assertFalse(glspServer.shutDown.get(), "A rejected client must not shut down the server");
   }

   public static class TestEndpoint extends GLSPServerEndpoint {}

   public static class TestClient extends Endpoint {
      final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
      final CompletableFuture<CloseReason> closed = new CompletableFuture<>();
      private Session session;

      @Override
      public void onOpen(final Session session, final EndpointConfig config) {
         this.session = session;
         session.addMessageHandler(String.class, messages::add);
      }

      @Override
      public void onClose(final Session session, final CloseReason closeReason) {
         closed.complete(closeReason);
      }

      void send(final String message) throws IOException {
         session.getBasicRemote().sendText(message);
      }

      void close() throws IOException {
         session.close();
      }
   }

   static class StubGLSPServer implements GLSPServer {
      final AtomicBoolean connected = new AtomicBoolean();
      final AtomicBoolean shutDown = new AtomicBoolean();
      final CountDownLatch shutDownCalled = new CountDownLatch(1);
      volatile String applicationId;

      @Override
      public CompletableFuture<InitializeResult> initialize(final InitializeParameters params) {
         applicationId = params.getApplicationId();
         return CompletableFuture.completedFuture(null);
      }

      @Override
      public CompletableFuture<Void> initializeClientSession(final InitializeClientSessionParameters params) {
         return CompletableFuture.completedFuture(null);
      }

      @Override
      public CompletableFuture<Void> disposeClientSession(final DisposeClientSessionParameters params) {
         return CompletableFuture.completedFuture(null);
      }

      @Override
      public void process(final ActionMessage message) {}

      @Override
      public void shutdown() {
         shutDown.set(true);
         shutDownCalled.countDown();
      }

      @Override
      public void connect(final GLSPClient client) {
         connected.set(true);
      }

      @Override
      public GLSPClient getClient() { return null; }

      @Override
      public boolean addListener(final GLSPServerListener listener) {
         return false;
      }

      @Override
      public boolean remove(final GLSPServerListener listener) {
         return false;
      }
   }
}
