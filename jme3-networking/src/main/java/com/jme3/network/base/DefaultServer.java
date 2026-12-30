/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.network.base;

import com.jme3.network.*;
import com.jme3.network.base.protocol.SerializerMessageProtocol;
import com.jme3.network.kernel.Endpoint;
import com.jme3.network.kernel.Kernel;
import com.jme3.network.kernel.KernelException;
import com.jme3.network.kernel.ws.WebSocketKernel;
import com.jme3.network.kernel.ws.WebSocketProtocol;
import com.jme3.network.message.ChannelInfoMessage;
import com.jme3.network.message.ClientRegistrationMessage;
import com.jme3.network.message.DisconnectMessage;
import com.jme3.network.service.HostedServiceManager;
import com.jme3.network.service.serializer.ServerSerializerRegistrationsService;
import java.io.IOException;
import java.net.BindException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLContext;

/**
 *  A default implementation of the Server interface that delegates
 *  its network connectivity to kernel.Kernel.
 *
 *  @version   $Revision$
 *  @author    Paul Speed
 */
public class DefaultServer implements Server
{
    private static final Logger log = Logger.getLogger(DefaultServer.class.getName());

    // First two channels are reserved for reliable and
    // unreliable
    private static final int CH_RELIABLE = 0;
    private static final int CH_UNRELIABLE = 1;
    private static final int CH_FIRST = 2;
    
    private boolean isRunning = false;
    private final AtomicInteger nextId = new AtomicInteger(0);
    private String gameName;
    private int version;
    private final KernelFactory kernelFactory = KernelFactory.DEFAULT;
    private KernelAdapter reliableAdapter;
    private KernelAdapter fastAdapter;
    private KernelAdapter webSocketAdapter;
    private WebSocketKernel webSocketKernel;
    private boolean webSocketEnabled;
    private int webSocketPort;
    private boolean explicitWebSocketPort;
    private Filter<String> originFilter;
    private Filter<ByteBuffer> messageFilter;
    private SSLContext webSocketSSLContext;
    private int connectionLimit;
    private final Set<Endpoint> primaryEndpoints = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<KernelAdapter> channels = new ArrayList<>();
    private final List<Integer> alternatePorts = new ArrayList<>();
    private final Redispatch dispatcher = new Redispatch();
    private final Map<Integer,HostedConnection> connections = new ConcurrentHashMap<>();
    private final Map<Endpoint,HostedConnection> endpointConnections 
                            = new ConcurrentHashMap<>();
    
    // Keeps track of clients for whom we've only received the UDP
    // registration message
    private final Map<Long,Connection> connecting = new ConcurrentHashMap<>();
    
    private final MessageListenerRegistry<HostedConnection> messageListeners 
                            = new MessageListenerRegistry<>();                        
    private final List<ConnectionListener> connectionListeners = new CopyOnWriteArrayList<>();
    
    private HostedServiceManager services;
    private MessageProtocol protocol = new SerializerMessageProtocol();
    
    /**
     * Creates a server with the specified game name, version, and primary kernels.
     *
     * @param gameName the expected game name
     * @param version the expected protocol version
     * @param reliable the reliable kernel
     * @param fast the optional fast kernel
     */
    public DefaultServer( String gameName, int version, Kernel reliable, Kernel fast )
    {
        if( reliable == null )
            throw new IllegalArgumentException( "Default server requires a reliable kernel instance." );
            
        this.gameName = gameName;
        this.version = version;
        this.services = new HostedServiceManager(this);        
        addStandardServices();
        
        reliableAdapter = new KernelAdapter(this, reliable, protocol, dispatcher, true);
        channels.add( reliableAdapter );
        if( fast != null ) {
            fastAdapter = new KernelAdapter(this, fast, protocol, dispatcher, false);
        }
        channels.add(fastAdapter);
    }

    /**
     * Creates a native server with a companion WebSocket listener for browser clients.
     */
    public DefaultServer(String gameName, int version, Kernel reliable, Kernel fast, int tcpPort) {
        this(gameName, version, reliable, fast);
        webSocketEnabled = true;
        webSocketPort = tcpPort == 0 ? 0 : WebSocketProtocol.defaultPort(tcpPort);
    }

    private void checkNotStarted() {
        if (isRunning) {
            throw new IllegalStateException("Configure connections before starting the server");
        }
    }

    @Override
    public void setWebSocketEnabled(boolean enabled) {
        checkNotStarted();
        webSocketEnabled = enabled;
    }

    @Override
    public boolean isWebSocketEnabled() {
        return webSocketEnabled;
    }

    @Override
    public void setWebSocketPort(int port) {
        checkNotStarted();
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid WebSocket port: " + port);
        }
        webSocketPort = port;
        explicitWebSocketPort = true;
    }

    @Override
    public int getWebSocketPort() {
        return webSocketEnabled ? webSocketPort : -1;
    }

    @Override
    public void setWebSocketOriginFilter(Filter<String> filter) {
        checkNotStarted();
        originFilter = filter;
    }

    @Override
    public void setConnectionLimit(int maximum) {
        checkNotStarted();
        if (maximum < 0) {
            throw new IllegalArgumentException("Connection limit cannot be negative");
        }
        connectionLimit = maximum;
    }

    @Override
    public void setWebSocketMessageFilter(Filter<ByteBuffer> filter) {
        checkNotStarted();
        messageFilter = filter;
    }

    @Override
    public void setWebSocketSSLContext(SSLContext context) {
        checkNotStarted();
        webSocketSSLContext = context;
    }

    private void initializeWebSocket() {
        if (!webSocketEnabled) {
            return;
        }
        try {
            WebSocketKernel kernel = new WebSocketKernel(webSocketPort, channels.size(), originFilter,
                    webSocketSSLContext, this::hasConnectionCapacity, messageFilter);
            kernel.initialize();
            webSocketPort = kernel.getPort();
            webSocketKernel = kernel;
            // Each envelope contains one complete message, so no TCP stream reassembly is needed.
            webSocketAdapter = new KernelAdapter(this, kernel, protocol, dispatcher, false);
        } catch (KernelException error) {
            if (explicitWebSocketPort || !(error.getCause() instanceof BindException)) {
                throw error;
            }
            webSocketEnabled = false;
            log.log(Level.WARNING, "WebSocket port {0} unavailable. Continuing with native transports.",
                    webSocketPort);
        }
    }

    /**
     * Adds the default hosted services.
     */
    protected void addStandardServices() {
        log.fine("Adding standard services...");
        services.addService(new ServerSerializerRegistrationsService());
    }

    @Override
    public String getGameName()
    {
        return gameName;
    }

    @Override
    public int getVersion()
    {
        return version;
    }
    
    @Override
    public HostedServiceManager getServices() 
    {
        return services;
    }

    @Override
    public int addChannel( int port )
    {
        if( isRunning )
            throw new IllegalStateException( "Channels cannot be added once server is started." );
 
        // Note: it does bug me that channels aren't 100% universal and
        // set up externally, but it requires a more invasive set of changes
        // for "connection types" and some kind of registry of kernel and
        // connector factories.  This really would be the best approach and
        // would allow all kinds of channel customization maybe... but for
        // now, we hard-code the standard connections and treat the +2 extras
        // differently.
            
        // Check for consistency with the channels list
        if( channels.size() - CH_FIRST != alternatePorts.size() )
            throw new IllegalStateException( "Channel and port lists do not match." ); 
            
        try {                                
            int result = alternatePorts.size(); 
            alternatePorts.add(port);
            
            Kernel kernel = kernelFactory.createKernel(result, port); 
            channels.add( new KernelAdapter(this, kernel, protocol, dispatcher, true) );
            
            return result;
        } catch( IOException e ) {
            throw new RuntimeException( "Error adding channel for port:" + port, e );
        } 
    } 

    /**
     * Validates an alternate server channel index.
     *
     * @param channel the channel index to validate
     */
    protected void checkChannel( int channel )
    {
        if( channel < MessageConnection.CHANNEL_DEFAULT_RELIABLE 
            || channel >= alternatePorts.size() ) {
            throw new IllegalArgumentException( "Channel is undefined:" + channel );
        }              
    }

    @Override
    public void start()
    {
        if( isRunning )
            throw new IllegalStateException( "Server is already started." );
            
        List<KernelAdapter> initialized = new ArrayList<>();
        try {
            for (KernelAdapter adapter : channels) {
                if (adapter != null) {
                    adapter.initialize();
                    initialized.add(adapter);
                }
            }
            initializeWebSocket();
        } catch (RuntimeException error) {
            for (KernelAdapter adapter : initialized) {
                try {
                    adapter.close();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    error.addSuppressed(interrupted);
                }
            }
            throw error;
        }
        for (KernelAdapter adapter : initialized) {
            adapter.start();
        }
        if (webSocketAdapter != null) {
            webSocketAdapter.start();
        }

        isRunning = true;
        
        // Start the services
        services.start();             
    }

    @Override
    public boolean isRunning()
    {
        return isRunning;
    }     
 
    @Override
    public void close() 
    {
        if( !isRunning )
            throw new IllegalStateException( "Server is not started." );
 
        // First stop the services since we are about to
        // kill the connections they are using
        services.stop();
 
        try {
            // Kill the adapters, they will kill the kernels
            if (webSocketAdapter != null) {
                webSocketAdapter.close();
                webSocketAdapter.flushEvents();
            }
            for (KernelAdapter adapter : channels) {
                if (adapter != null) {
                    adapter.close();
                }
            }
            
            isRunning = false;
            
            // Now terminate all of the services.
            services.terminate();             
        } catch( InterruptedException e ) {
            throw new RuntimeException( "Interrupted while closing", e );
        }                               
    }
 
    @Override
    public void broadcast( Message message )
    {
        broadcast( null, message );
    }

    @Override
    public void broadcast( Filter<? super HostedConnection> filter, Message message )
    {
        if( log.isLoggable(Level.FINER) ) {
            log.log(Level.FINER, "broadcast({0}, {1})", new Object[]{filter, message});
        }
        
        if( connections.isEmpty() )
            return;
 
        ByteBuffer buffer = protocol.toByteBuffer(message, null);
 
        FilterAdapter adapter = filter == null ? null : new FilterAdapter(filter);
               
        int channel = message.isReliable() || fastAdapter == null ? CH_RELIABLE : CH_UNRELIABLE;
        broadcastChannel(channel, adapter, buffer);
    }

    private int resolveChannel(int channel) {
        int index = channel + CH_FIRST;
        return index == CH_UNRELIABLE && fastAdapter == null ? CH_RELIABLE : index;
    }

    private void broadcastChannel(int channel, FilterAdapter filter, ByteBuffer buffer) {
        if (webSocketKernel != null) {
            Filter<Endpoint> registered = filter == null ? (Endpoint p) -> getConnection(p) != null : filter;
            webSocketKernel.broadcast(channel, registered, buffer);
        }
        channels.get(channel).broadcast(filter, buffer, channel != CH_UNRELIABLE, false);
    }

    @Override
    public void broadcast( int channel, Filter<? super HostedConnection> filter, Message message )
    {
        if( log.isLoggable(Level.FINER) ) {
            log.log(Level.FINER, "broadcast({0}, {1}. {2})", new Object[]{channel, filter, message});
        }
        
        if( connections.isEmpty() )
            return;

        checkChannel(channel);
        
        ByteBuffer buffer = protocol.toByteBuffer(message, null);
 
        FilterAdapter adapter = filter == null ? null : new FilterAdapter(filter);

        broadcastChannel(resolveChannel(channel), adapter, buffer);
    }

    @Override
    public HostedConnection getConnection( int id )
    {
        return connections.get(id);
    }     
 
    @Override
    public boolean hasConnections()
    {
        return !connections.isEmpty();
    }
 
    @Override
    public Collection<HostedConnection> getConnections()
    {
        return Collections.unmodifiableCollection(connections.values());
    } 
 
    @Override
    public void addConnectionListener( ConnectionListener listener )
    {
        connectionListeners.add(listener);   
    }
 
    @Override
    public void removeConnectionListener( ConnectionListener listener )
    {
        connectionListeners.remove(listener);   
    }     
    
    @Override
    public void addMessageListener( MessageListener<? super HostedConnection> listener )
    {
        messageListeners.addMessageListener( listener );
    } 

    @Override
    public void addMessageListener( MessageListener<? super HostedConnection> listener, Class... classes )
    {
        messageListeners.addMessageListener( listener, classes );
    } 

    @Override
    public void removeMessageListener( MessageListener<? super HostedConnection> listener )
    {
        messageListeners.removeMessageListener( listener );
    } 

    @Override
    public void removeMessageListener( MessageListener<? super HostedConnection> listener, Class... classes )
    {
        messageListeners.removeMessageListener( listener, classes );
    }
 
    /**
     * Dispatches a received message to registered listeners.
     *
     * @param source the hosted connection that sent the message, or null
     * @param m the received message
     */
    protected void dispatch( HostedConnection source, Message m )
    {
        if( log.isLoggable(Level.FINER) ) {
            log.log(Level.FINER, "{0} received:{1}", new Object[]{source, m});
        }
        
        if( source == null ) {
            messageListeners.messageReceived( source, m );
        } else {
        
            // A semi-heavy handed way to make sure the listener
            // doesn't get called at the same time from two different
            // threads for the same hosted connection.
            synchronized( source ) {
                messageListeners.messageReceived( source, m );
            }
        }
    }

    /**
     * Notifies registered listeners that a connection was added.
     *
     * @param conn the added connection
     */
    protected void fireConnectionAdded( HostedConnection conn )
    {
        for( ConnectionListener l : connectionListeners ) {
            l.connectionAdded( this, conn );
        }
    }            

    /**
     * Notifies registered listeners that a connection was removed.
     *
     * @param conn the removed connection
     */
    protected void fireConnectionRemoved( HostedConnection conn )
    {
        for( ConnectionListener l : connectionListeners ) {
            l.connectionRemoved( this, conn );
        }
    }            

    /**
     * Returns the internal channel index for the specified adapter or -1 if not found
     *
     * @param ka the kernel adapter
     * @return the adapter index
     */
    protected int getChannel( KernelAdapter ka )
    {
        return channels.indexOf(ka);
    }

    private synchronized boolean hasConnectionCapacity() {
        return connectionLimit == 0 || primaryEndpoints.size() < connectionLimit;
    }

    /**
     * Reserves one slot per primary endpoint. A TCP accept can race with a
     * WebSocket upgrade, so the handshake's capacity check alone is insufficient.
     */
    void connectionOpened(KernelAdapter adapter, Endpoint endpoint) {
        if (connectionLimit == 0 || (adapter != reliableAdapter && adapter != webSocketAdapter)) {
            return;
        }
        synchronized (this) {
            if (primaryEndpoints.size() < connectionLimit) {
                primaryEndpoints.add(endpoint);
                return;
            }
        }
        endpoint.close(true);
    }

    /**
     * Registers or completes registration for a connecting client.
     *
     * @param ka the adapter that received the registration
     * @param p the endpoint that sent the registration
     * @param m the registration message
     */
    protected void registerClient( KernelAdapter ka, Endpoint p, ClientRegistrationMessage m )
    {
        Connection addedConnection = null;

        // Generally this will only be called by one thread, but it's
        // so important that I won't take chances.
        synchronized( this ) {       
            // Grab the random ID that the client created when creating
            // its two registration messages
            long tempId = m.getId();
 
            // See if we already have one
            // All browser channels share one transport connection.
            boolean browser = ka == webSocketAdapter;
            if ((browser || ka == reliableAdapter) && (!p.isConnected() || getConnection(p) != null
                    || (connectionLimit > 0 && !primaryEndpoints.contains(p)))) {
                return;
            }
            Connection c = browser ? null : connecting.remove(tempId);
            if( c == null ) {
                c = new Connection(channels.size());
                log.log( Level.FINE, "Registering client for endpoint, pass 1:{0}.", p );
            } else {
                log.log( Level.FINE, "Refining client registration for endpoint:{0}.", p );
            } 
          
            // Fill in what we now know
            int channel = browser ? CH_RELIABLE : getChannel(ka);
            c.setChannel(channel, p);
            if (browser) {
                for (int i = CH_UNRELIABLE; i < channels.size(); i++) {
                    if (channels.get(i) != null) {
                        c.setChannel(i, webSocketKernel.channel(p, i));
                    }
                }
            }
            log.log( Level.FINE, "Setting up channel:{0}", channel );
 
            // If it's channel 0, then this is the initial connection,
            // and we will send the connection information.
            if( channel == CH_RELIABLE ) {
                // Validate the name and version which is only sent
                // over the reliable connection at this point.
                if( !getGameName().equals(m.getGameName()) 
                    || getVersion() != m.getVersion() ) {
 
                    log.log( Level.FINE, "Kicking client due to name/version mismatch:{0}.", c );
            
                    // Need to kick them off... I may regret doing this from within
                    // the sync block but the alternative is more code
                    c.close( "Server client mismatch, server:" + getGameName() + " v" + getVersion()
                             + "  client:" + m.getGameName() + " v" + m.getVersion() );
                    return;                        
                }
                
                // Else send the extra channel information to the client
                if( !alternatePorts.isEmpty() ) {
                    ChannelInfoMessage cim = new ChannelInfoMessage( m.getId(), alternatePorts );
                    c.send(cim);
                }
            }

            if( c.isComplete() ) {             
                // Then we are fully connected
                if( connections.put( c.getId(), c ) == null ) {
                
                    for( Endpoint cp : c.channels ) {
                        if (cp == null || (browser && cp != p)) {
                            continue;
                        }
                        endpointConnections.put( cp, c );
                    } 
 
                    addedConnection = c;               
                }
            } else {
                // Need to keep getting channels, so we'll keep it in
                // the map.
                connecting.put(tempId, c);
            } 
        }
 
        // Best to do this outside of the synch block to avoid
        // over synchronizing which is the path to deadlocks
        if( addedConnection != null ) {       
            log.log( Level.FINE, "Client registered:{0}.", addedConnection );
            
            // Send the ID back to the client letting it know it's
            // fully connected.
            m = new ClientRegistrationMessage();
            m.setId( addedConnection.getId() );
            m.setReliable(true);
            addedConnection.send(m);
            
            // Now we can notify the listeners about the
            // new connection.
            fireConnectionAdded( addedConnection );
            
            // Send a second registration message with an invalid ID
            // to let the connection know that it can start its services
            m = new ClientRegistrationMessage();
            m.setId(-1);
            m.setReliable(true);
            addedConnection.send(m);            
        }            
    }

    /**
     * Resolves a hosted connection from an endpoint.
     *
     * @param endpoint the endpoint to resolve
     * @return the hosted connection, or null if none is mapped
     */
    protected HostedConnection getConnection( Endpoint endpoint )
    {
        return endpointConnections.get(endpoint);       
    } 

    /**
     * Removes partially connected state associated with the specified endpoint.
     *
     * @param p the endpoint to remove
     */
    protected void removeConnecting( Endpoint p ) 
    {
        // No easy lookup for connecting Connections
        // from endpoint.
        for( Map.Entry<Long,Connection> e : connecting.entrySet() ) {
            if( e.getValue().hasEndpoint(p) ) {
                connecting.remove(e.getKey());
                return;
            } 
        }
    }

    /**
     * Handles closure of an endpoint and removes any associated connection state.
     *
     * @param p the closed endpoint
     */
    protected void connectionClosed( Endpoint p )
    {
        if( p.isConnected() ) {
            log.log( Level.FINE, "Connection closed:{0}.", p );
        } else {
            log.log( Level.FINE, "Connection closed:{0}.", p );
        }
        
        // Try to find the endpoint in all ways that it might
        // exist.  Note: by this point the raw network channel is 
        // closed already.
    
        // Also note: this method will be called multiple times per
        // HostedConnection if it has multiple endpoints.
 
        Connection removed;
        synchronized( this ) {             
            primaryEndpoints.remove(p);
            // Just in case the endpoint was still connecting
            removeConnecting(p);

            // And the regular management
            removed = (Connection)endpointConnections.remove(p);
            if( removed != null ) {
                connections.remove( removed.getId() );                
            }
            
            log.log( Level.FINE, "Connections size:{0}", connections.size() );
            log.log( Level.FINE, "Endpoint mappings size:{0}", endpointConnections.size() );
        }
        
        // Better not to fire events while we hold a lock
        // so always do this outside the synch block.
        // Note: checking removed.closed just to avoid spurious log messages
        //       since in general we are called back for every endpoint closing.
        if( removed != null && !removed.closed ) {
        
            log.log( Level.FINE, "Client closed:{0}.", removed );
            
            removed.closeConnection();
        }
    }

    /**
     * Hosted connection implementation backed by one or more endpoints.
     */
    protected class Connection implements HostedConnection
    {
        private final int id;
        private boolean closed;
        private Endpoint[] channels;
        private int setChannelCount = 0; 
       
        private final Map<String,Object> sessionData = new ConcurrentHashMap<>();       
        
        /**
         * Creates a hosted connection state holder.
         *
         * @param channelCount the number of endpoint slots to allocate
         */
        public Connection( int channelCount )
        {
            id = nextId.getAndIncrement();
            channels = new Endpoint[channelCount];
        }
        
        boolean hasEndpoint( Endpoint p )
        {
            for( Endpoint e : channels ) {
                if( p == e ) {
                    return true;
                }
            }
            return false;
        }
 
        void setChannel( int channel, Endpoint p )
        {
            if( channels[channel] != null && channels[channel] != p ) {
                throw new RuntimeException( "Channel has already been set:" + channel 
                                            + " = " + channels[channel] + ", cannot be set to:" + p );
            }
            channels[channel] = p;
            if( p != null )
                setChannelCount++;
        }
        
        boolean isComplete()
        {
            return setChannelCount == channels.length - (fastAdapter == null ? 1 : 0);
        }
 
        @Override
        public Server getServer()
        {   
            return DefaultServer.this;
        }     
       
        @Override
        public int getId()
        {
            return id;
        }
 
        @Override
        public String getAddress()
        {            
            return channels[CH_RELIABLE] == null ? null : channels[CH_RELIABLE].getAddress();
        }
       
        @Override
        public void send( Message message )
        {
            if( log.isLoggable(Level.FINER) ) {
                log.log(Level.FINER, "send({0})", message);
            }
            ByteBuffer buffer = protocol.toByteBuffer(message, null);
            if( message.isReliable() || channels[CH_UNRELIABLE] == null ) {
                channels[CH_RELIABLE].send( buffer );
            } else {
                channels[CH_UNRELIABLE].send( buffer );
            }
        }

        @Override
        public void send( int channel, Message message )
        {
            if( log.isLoggable(Level.FINER) ) {
                log.log(Level.FINER, "send({0}, {1})", new Object[]{channel, message});
            }
            checkChannel(channel);
            ByteBuffer buffer = protocol.toByteBuffer(message, null);
            channels[resolveChannel(channel)].send(buffer);
        }
 
        /**
         * Closes all endpoints associated with this hosted connection.
         */
        protected void closeConnection()
        {
            if( closed ) 
                return;
            closed = true;
            
            // Make sure all endpoints are closed.  Note: reliable
            // should always already be closed through all paths that I
            // can conceive... but it doesn't hurt to be sure. 
            for( Endpoint p : channels ) {
                if( p == null || !p.isConnected() ) 
                    continue;
                p.close();
            }
        
            fireConnectionRemoved( this );
        }
        
        @Override
        public void close( String reason )
        {
            // Send a reason
            DisconnectMessage m = new DisconnectMessage();
            m.setType( DisconnectMessage.KICK );
            m.setReason( reason );
            m.setReliable( true );
            send( m );
            
            // Just close the reliable endpoint
            // fast.  Will be cleaned up as a side effect
            // when closeConnection() is called by the
            // connectionClosed() endpoint callback.
            if( channels[CH_RELIABLE] != null ) {
                // Close with flush to ensure our
                // message gets out.
                channels[CH_RELIABLE].close(true);
            }
        }
        
        @Override
        public Object setAttribute( String name, Object value )
        {
            if( value == null )
                return sessionData.remove(name);
            return sessionData.put(name, value);
        }
    
        @SuppressWarnings("unchecked")
        @Override
        public <T> T getAttribute( String name )
        {
            return (T)sessionData.get(name);
        }             

        @Override
        public Set<String> attributeNames()
        {
            return Collections.unmodifiableSet(sessionData.keySet());
        }           
        
        @Override
        public String toString()
        {
            return "Connection[ id=" + id + ", reliable=" + channels[CH_RELIABLE] 
                                     + ", fast=" + channels[CH_UNRELIABLE] + " ]"; 
        }  
    } 

    /**
     * Bridges kernel adapter callbacks back into the server.
     */
    protected class Redispatch implements MessageListener<HostedConnection>
    {
        /**
         * Creates the redispatch bridge.
         */
        public Redispatch() {
        }
        @Override
        public void messageReceived( HostedConnection source, Message m )
        {
            dispatch( source, m );
        }
    }                                          
     
    /**
     * Adapts hosted-connection filters to endpoint filters.
     */
    protected class FilterAdapter implements Filter<Endpoint>
    {
        private final Filter<? super HostedConnection> delegate;
        
        /**
         * Creates a filter adapter.
         *
         * @param delegate the hosted-connection filter to delegate to
         */
        public FilterAdapter( Filter<? super HostedConnection> delegate )
        {
            this.delegate = delegate;
        }
        
        @Override
        public boolean apply( Endpoint input )
        {
            HostedConnection conn = getConnection( input );
            if( conn == null )
                return false;
            return delegate.apply(conn);
        } 
    }     
}
