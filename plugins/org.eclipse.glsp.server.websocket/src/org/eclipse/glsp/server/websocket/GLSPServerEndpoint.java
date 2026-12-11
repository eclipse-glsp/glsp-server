/*******************************************************************************
 * Copyright (c) 2019-2026 EclipseSource and others.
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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.glsp.server.gson.ServerGsonConfigurator;
import org.eclipse.glsp.server.protocol.GLSPClient;
import org.eclipse.glsp.server.protocol.GLSPServer;
import org.eclipse.lsp4j.jsonrpc.Launcher.Builder;
import org.eclipse.lsp4j.jsonrpc.MessageConsumer;
import org.eclipse.lsp4j.websocket.jakarta.WebSocketEndpoint;

import com.google.gson.GsonBuilder;
import com.google.inject.Inject;

import jakarta.websocket.CloseReason;
import jakarta.websocket.CloseReason.CloseCodes;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;

/**
 * WebSocket endpoint that connects a client to the {@link GLSPServer} via JSON-RPC.
 * <p>
 * If the {@link #getConnectionTokenProvider() connection token provider} returns a token, the client has to pass it as
 * the {@value #CONNECTION_TOKEN_PARAMETER} query parameter of the WebSocket URL. Otherwise the session is closed with
 * {@link CloseCodes#VIOLATED_POLICY} before the JSON-RPC connection is set up, so the server never sees a message.
 */
public class GLSPServerEndpoint extends WebSocketEndpoint<GLSPClient> {
   public static final int MAX_TEXT_MESSAGE_BUFFER_SIZE = 8388608;
   public static final String CONNECTION_TOKEN_PARAMETER = "token";

   private static final Logger LOGGER = LogManager.getLogger(GLSPServerEndpoint.class);
   private static final ConnectionTokenProvider ENVIRONMENT_TOKEN_PROVIDER = ConnectionTokenProvider.fromEnvironment();

   @Inject
   protected ServerGsonConfigurator gsonConfigurator;

   @Inject
   protected GLSPServer glspServer;

   @Inject(optional = true)
   protected ConnectionTokenProvider connectionTokenProvider;

   /** Whether the JSON-RPC connection has been set up, i.e. the client passed the connection token check. */
   protected volatile boolean connected;

   @Override
   protected void configure(final Builder<GLSPClient> builder) {
      builder.setLocalService(glspServer)
         .setRemoteInterface(GLSPClient.class)
         .wrapMessages(messageWrapper())
         .configureGson(gsonConfigurator::configureGsonBuilder);
   }

   protected Consumer<GsonBuilder> configureGson() {
      return (builder) -> gsonConfigurator.configureGsonBuilder(builder);
   }

   protected Function<MessageConsumer, MessageConsumer> messageWrapper() {
      return Function.identity();
   }

   @Override
   protected void connect(final Collection<Object> localServices, final GLSPClient remoteProxy) {
      glspServer.connect(remoteProxy);
   }

   @Override
   public void onOpen(final Session session, final EndpointConfig config) {
      configureSession(session);
      if (!hasValidConnectionToken(session)) {
         closeSession(session, "Missing or invalid connection token");
         return;
      }
      super.onOpen(session, config);
      connected = true;
   }

   protected void configureSession(final Session session) {
      session.setMaxTextMessageBufferSize(MAX_TEXT_MESSAGE_BUFFER_SIZE);
   }

   /**
    * Sets the provider of the connection token, replacing an injected one. Embedders that create the endpoint
    * themselves, e.g. in {@link GLSPConfigurator#getEndpointInstance(Class)}, use this to enforce their token
    * independently of how their injector is configured.
    *
    * @param connectionTokenProvider the provider of the token that clients have to send
    */
   public void setConnectionTokenProvider(final ConnectionTokenProvider connectionTokenProvider) {
      this.connectionTokenProvider = connectionTokenProvider;
   }

   /**
    * Returns the {@link ConnectionTokenProvider} that was set or injected, or
    * {@link ConnectionTokenProvider#fromEnvironment()} if there is none. A set or injected provider takes precedence
    * even if it returns no token.
    *
    * @return the provider of the token that clients have to send
    */
   protected ConnectionTokenProvider getConnectionTokenProvider() {
      return connectionTokenProvider != null ? connectionTokenProvider : ENVIRONMENT_TOKEN_PROVIDER;
   }

   protected boolean hasValidConnectionToken(final Session session) {
      Optional<String> expected = getConnectionTokenProvider().getConnectionToken().filter(token -> !token.isBlank());
      if (expected.isEmpty()) {
         return true;
      }
      List<String> actual = session.getRequestParameterMap().get(CONNECTION_TOKEN_PARAMETER);
      // Constant-time comparison so the response time does not leak how much of the token matched.
      return actual != null && actual.size() == 1
         && MessageDigest.isEqual(actual.get(0).getBytes(StandardCharsets.UTF_8),
            expected.get().getBytes(StandardCharsets.UTF_8));
   }

   protected void closeSession(final Session session, final String reason) {
      LOGGER.warn("Closing WebSocket session " + session.getId() + ": " + reason);
      try {
         session.close(new CloseReason(CloseCodes.VIOLATED_POLICY, reason));
      } catch (IOException e) {
         LOGGER.error("Failed to close WebSocket session " + session.getId(), e);
      }
   }

   @Override
   public void onClose(final Session session, final CloseReason closeReason) {
      // A rejected client never got a JSON-RPC connection and must not be able to shut down the server.
      if (connected) {
         glspServer.shutdown();
      }
   }
}
