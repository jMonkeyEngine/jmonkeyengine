package com.jme3.input.sdl;

import com.jme3.util.BufferUtils;
import com.jme3.util.res.Resources;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads the SDL game controller database.
 */
public class SdlGameControllerDb {
    private static final Logger LOGGER = Logger.getLogger(SdlGameControllerDb.class.getName());

    /**
     * Loads a game controller database resource into a direct buffer.
     *
     * @param path resource path
     * @return buffer holding the database
     * @throws Exception if the resource cannot be read
     */
    public static ByteBuffer getGamecontrollerDb(String path) throws Exception {
        try ( InputStream gamecontrollerdbIs = Resources.getResourceAsStream(path)) {
            if(gamecontrollerdbIs == null) throw new Exception("Resource not found");

            ByteArrayOutputStream bos = new ByteArrayOutputStream();

            byte data[] = new byte[4096];
            int read;
            while ((read = gamecontrollerdbIs.read(data)) != -1) {
                bos.write(data, 0, read);
            }
            data = bos.toByteArray();

            ByteBuffer gamecontrollerdb = BufferUtils.createByteBuffer(data.length + 1);
            gamecontrollerdb.put(data);
            gamecontrollerdb.put((byte)0); // null-terminate
            gamecontrollerdb.flip();
            LOGGER.log(Level.INFO, "Loaded gamecontrollerdb from {0}", path);
            return gamecontrollerdb;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Unable to load "+path+" ", e);
            throw e;
        }
    }
}