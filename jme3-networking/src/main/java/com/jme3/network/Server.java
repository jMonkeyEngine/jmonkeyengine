/*
 * Copyright (c) 2009-2012 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.network;

import com.jme3.network.service.HostedServiceManager;
import java.nio.ByteBuffer;
import java.util.Collection;
import javax.net.ssl.SSLContext;

/**
 *  Represents a host that can send and receive messages to
 *  a set of remote client connections.
 *  
 *  @version   $Revision$
 *  @author    Paul Speed
 */
public interface Server
{
    /**
     * Sets the maximum number of simultaneous clients before the server starts.
     * Each primary TCP or WebSocket connection occupies one slot, including during
     * registration. UDP and additional reliable channels share the client's slot.
     *
     * @param maximum the number of clients to allow, or zero for no limit (the default)
     * @throws IllegalArgumentException if the limit is negative
     * @throws IllegalStateException if the server is already running
     */
    default void setConnectionLimit(int maximum) {
        throw new UnsupportedOperationException("Connection limits unavailable");
    }

    /**
     * Enables or disables browser connections before start. Network servers enable them by default.
     */
    default void setWebSocketEnabled(boolean enabled) {
        if (enabled) {
            throw new UnsupportedOperationException("WebSocket transport unavailable");
        }
    }

    /**
     * Returns whether browser connections are enabled.
     */
    default boolean isWebSocketEnabled() {
        return false;
    }

    /**
     * Sets an explicit listening port before start. Zero requests an ephemeral port.
     */
    default void setWebSocketPort(int port) {
        throw new UnsupportedOperationException("WebSocket transport unavailable");
    }

    /**
     * Returns the configured or bound WebSocket port, or -1 if disabled.
     */
    default int getWebSocketPort() {
        return -1;
    }

    /**
     * Sets the WebSocket origin filter before the server starts. By default, the server
     * accepts all origins. Set a filter to restrict which websites can connect.
     *
     * @param filter checks the Origin header (empty if absent), or null to allow all origins
     */
    default void setWebSocketOriginFilter(Filter<String> filter) {
        throw new UnsupportedOperationException("WebSocket transport unavailable");
    }

    /**
     * Filters browser messages before deserialization. The read-only buffer starts at the serializer ID.
     * The filter must also accept the initial client registration message.
     */
    default void setWebSocketMessageFilter(Filter<ByteBuffer> filter) {
        throw new UnsupportedOperationException("WebSocket transport unavailable");
    }

    /**
     * Configures direct TLS before start. Leave unset for plain WebSockets or a TLS reverse proxy.
     */
    default void setWebSocketSSLContext(SSLContext context) {
        throw new UnsupportedOperationException("WebSocket transport unavailable");
    }

    /**
     *  Returns the 'game name' for this server.  This should match the
     *  'game name' set on connecting clients or they will be turned away.
     *
     *  @return the server game name
     */
    public String getGameName();
 
    /**
     *  Returns the game-specific version of this server used for detecting
     *  mismatched clients.
     *
     *  @return the server protocol version
     */   
    public int getVersion();

    /**
     *  Returns the manager for hosted services.  Hosted services extend
     *  the functionality of the server.
     *
     *  @return the hosted service manager
     */
    public HostedServiceManager getServices();     

    /**
     *  Sends the specified message to all connected clients.
     *
     *  @param message the message to broadcast
     */ 
    public void broadcast( Message message );

    /**
     *  Sends the specified message to all connected clients that match
     *  the filter.  If no filter is specified then this is the same as
     *  calling broadcast(message) and the message will be delivered to
     *  all connections.
     *  <p>Examples:</p>
     *  <pre>
     *    // Broadcast to connections: conn1, conn2, and conn3
     *    server.broadcast( Filters.in( conn1, conn2, conn3 ), message );
     *
     *    // Broadcast to all connections exception source
     *    server.broadcast( Filters.notEqualTo( source ), message );
     *  </pre>
     *
     *  @param filter the connection filter, or null to target all connections
     *  @param message the message to broadcast
     */ 
    public void broadcast( Filter<? super HostedConnection> filter, Message message );

    /**
     *  Sends the specified message over the specified alternate channel to all connected 
     *  clients that match the filter.  If no filter is specified then this is the same as
     *  calling broadcast(message) and the message will be delivered to
     *  all connections.
     *  <p>Examples:</p>
     *  <pre>
     *    // Broadcast to connections: conn1, conn2, and conn3
     *    server.broadcast( Filters.in( conn1, conn2, conn3 ), message );
     *
     *    // Broadcast to all connections exception source
     *    server.broadcast( Filters.notEqualTo( source ), message );
     *  </pre>
     *
     *  @param channel the alternate channel to use
     *  @param filter the connection filter, or null to target all connections
     *  @param message the message to broadcast
     */ 
    public void broadcast( int channel, Filter<? super HostedConnection> filter, Message message );

    /**
     *  Start the server so that it will begin accepting new connections
     *  and processing messages.
     */
    public void start();

    /**
     *  Adds an alternate channel to the server, using the specified port.  This is an 
     *  entirely separate connection where messages are sent and received in parallel 
     *  to the two primary default channels.  All channels must be added before the connection
     *  is started.
     *  Returns the ID of the created channel for use when specifying the channel in send or 
     *  broadcast calls.  The ID is returned entirely out of convenience since the IDs
     *  are predictably incremented.  The first channel is 0, second is 1, and so on.
     *
     *  @param port the port to bind for the new channel
     *  @return the newly assigned channel id
     */
    public int addChannel( int port ); 

    /**
     *  Returns true if the server has been started.
     *
     *  @return true if the server is running
     */
    public boolean isRunning();     
 
    /**
     *  Closes all client connections, stops and running processing threads, and
     *  closes the host connection.
     */   
    public void close();
 
    /**
     *  Retrieves a hosted connection by ID.
     *
     *  @param id the server-assigned connection id
     *  @return the matching connection, or null if none exists
     */
    public HostedConnection getConnection( int id );     
 
    /**
     *  Retrieves a read-only collection of all currently connected connections.
     *
     *  @return the current hosted connections
     */
    public Collection<HostedConnection> getConnections(); 
 
    /**
     *  Returns true if the server has active connections at the time of this
     *  call.
     *
     *  @return true if at least one connection is active
     */
    public boolean hasConnections();
    
    /**
     *  Adds a listener that will be notified when new hosted connections
     *  arrive.
     *
     *  @param listener the listener to add
     */
    public void addConnectionListener( ConnectionListener listener );
 
    /**
     *  Removes a previously registered connection listener.
     *
     *  @param listener the listener to remove
     */   
    public void removeConnectionListener( ConnectionListener listener );     
    
    /**
     *  Adds a listener that will be notified when any message or object
     *  is received from one of the clients.
     *
     *  <p>Note about MessageListener multithreading: on the server, message events may
     *  be delivered by more than one thread depending on the server
     *  implementation used.  Listener implementations should treat their
     *  shared data structures accordingly and set them up for multithreaded 
     *  access.  The only threading guarantee is that for a single
     *  HostedConnection, there will only ever be one thread at a time
     *  and the messages will always be delivered to that connection in the 
     *  order that they were delivered.  This is the only restriction placed
     *  upon server message dispatch pool implementations.</p>   
     *
     *  @param listener the listener to add
     */
    public void addMessageListener( MessageListener<? super HostedConnection> listener ); 

    /**
     *  Adds a listener that will be notified when messages of the specified
     *  types are received from one of the clients.
     *
     *  @param listener the listener to add
     *  @param classes the message classes to match
     */
    public void addMessageListener( MessageListener<? super HostedConnection> listener, Class... classes ); 

    /**
     *  Removes a previously registered wildcard listener.  This does
     *  not remove this listener from any type-specific registrations.
     *
     *  @param listener the listener to remove
     */
    public void removeMessageListener( MessageListener<? super HostedConnection> listener ); 

    /**
     *  Removes a previously registered type-specific listener from
     *  the specified types.
     *
     *  @param listener the listener to remove
     *  @param classes the message classes to unregister
     */
    public void removeMessageListener( MessageListener<? super HostedConnection> listener, Class... classes ); 
    
     
}
