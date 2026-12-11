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

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.eclipse.jetty.ee10.websocket.jakarta.server.config.ContainerDefaultConfigurator;

import com.google.inject.Injector;

import jakarta.websocket.Extension;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;
import jakarta.websocket.server.ServerEndpointConfig.Configurator;

/**
 * Configures the {@link GLSPServerEndpoint}: creates an endpoint instance per connection via Guice and only accepts
 * WebSocket upgrades from loopback origins and the configured allowed origins (see {@link #checkOrigin(String)}).
 */
public class GLSPConfigurator extends Configurator {
   protected static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

   protected Configurator containerConfigurator;
   protected final Supplier<Injector> injector;
   protected final Set<String> allowedOrigins;

   public GLSPConfigurator(final Supplier<Injector> injector) {
      this(injector, Set.of());
   }

   /**
    * @param injector       supplies a new injector per connection
    * @param allowedOrigins origins accepted in addition to the loopback ones, e.g.
    *                          <code>https://glsp.example.com</code>. Needed if pages of another origin connect to the
    *                          server, e.g. through a reverse proxy. See {@link #normalizeOrigin(String)}.
    * @throws IllegalArgumentException if an allowed origin is not an <code>http</code> or <code>https</code> origin
    */
   public GLSPConfigurator(final Supplier<Injector> injector, final Collection<String> allowedOrigins) {
      this.injector = injector;
      this.allowedOrigins = allowedOrigins.stream().map(GLSPConfigurator::normalizeOrigin)
         .collect(Collectors.toUnmodifiableSet());
   }

   /**
    * Serializes an origin the way browsers send it in the <code>Origin</code> header: lower-case scheme and host, and
    * the port only if it is not the default port of the scheme. A trailing path is ignored, so
    * <code>https://GLSP.example.com:443/</code> becomes <code>https://glsp.example.com</code>.
    *
    * @param origin an <code>http</code> or <code>https</code> origin
    * @return the origin as browsers send it
    * @throws IllegalArgumentException if the value is not an <code>http</code> or <code>https</code> origin, e.g.
    *                                     <code>null</code>, the origin of sandboxed and opaque documents
    */
   public static String normalizeOrigin(final String origin) {
      try {
         URI uri = new URI(origin.trim());
         String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
         if (!isHttpScheme(scheme) || uri.getHost() == null) {
            throw new IllegalArgumentException("Not an http or https origin: " + origin);
         }
         String host = uri.getHost().toLowerCase(Locale.ROOT);
         return isDefaultPort(scheme, uri.getPort()) ? scheme + "://" + host : scheme + "://" + host + ":" + uri.getPort();
      } catch (URISyntaxException e) {
         throw new IllegalArgumentException("Not an http or https origin: " + origin, e);
      }
   }

   private static boolean isHttpScheme(final String scheme) {
      return "http".equals(scheme) || "https".equals(scheme);
   }

   private static boolean isDefaultPort(final String scheme, final int port) {
      return port == -1 || "http".equals(scheme) && port == 80 || "https".equals(scheme) && port == 443;
   }

   Configurator getContainerConfigurator() {
      if (containerConfigurator == null) {
         ServiceLoader<Configurator> loader = ServiceLoader
            .load(jakarta.websocket.server.ServerEndpointConfig.Configurator.class);
         if (loader.iterator().hasNext()) {
            containerConfigurator = loader.iterator().next();
         } else {
            containerConfigurator = new ContainerDefaultConfigurator();
         }
      }
      return containerConfigurator;
   }

   @Override
   public String getNegotiatedSubprotocol(final List<String> supported, final List<String> requested) {
      return this.getContainerConfigurator().getNegotiatedSubprotocol(supported, requested);
   }

   @Override
   public List<Extension> getNegotiatedExtensions(final List<Extension> installed, final List<Extension> requested) {
      return this.getContainerConfigurator().getNegotiatedExtensions(installed, requested);
   }

   /**
    * Accepts WebSocket upgrades from <code>http</code> and <code>https</code> origins on a loopback host
    * (<code>localhost</code>, <code>127.0.0.1</code> or <code>[::1]</code>) on any port, and from the allowed origins
    * passed to {@link #GLSPConfigurator(Supplier, Collection)}. This prevents web pages from other origins from
    * connecting to a server that listens on localhost. Subclasses can override this method to change the policy.
    * <p>
    * Requests without an <code>Origin</code> header are accepted. Browsers always send the header on WebSocket
    * upgrades, so a missing header indicates a non-browser client (e.g. a Node.js process), which could set any
    * origin it likes anyway.
    */
   @Override
   public boolean checkOrigin(final String originHeaderValue) {
      if (originHeaderValue == null) {
         return true;
      }
      return isLoopbackOrigin(originHeaderValue)
         || allowedOrigins.contains(originHeaderValue.toLowerCase(Locale.ROOT));
   }

   protected boolean isLoopbackOrigin(final String origin) {
      try {
         URI uri = new URI(origin);
         String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
         String host = uri.getHost();
         return isHttpScheme(scheme)
            && host != null && LOOPBACK_HOSTS.contains(host.toLowerCase(Locale.ROOT));
      } catch (URISyntaxException e) {
         return false;
      }
   }

   @Override
   public <T> T getEndpointInstance(final Class<T> endpointClass) throws InstantiationException {
      // This is invoked on each new client connection; so we need a new Injector instance.
      Injector injector = this.injector.get();
      return injector.getInstance(endpointClass);
   }

   @Override
   public void modifyHandshake(final ServerEndpointConfig sec, final HandshakeRequest request,
      final HandshakeResponse response) {
      /* do nothing */
   }
}
