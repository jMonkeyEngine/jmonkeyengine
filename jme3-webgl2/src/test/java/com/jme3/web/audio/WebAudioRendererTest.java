package com.jme3.web.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jme3.audio.AudioNode;
import com.jme3.audio.AudioSource;
import org.junit.jupiter.api.Test;

class WebAudioRendererTest {
    @Test
    void emptySourceDoesNotAllocateAChannel() {
        WebAudioRenderer renderer = new WebAudioRenderer();
        AudioNode source = new AudioNode();
        renderer.playSource(source);
        renderer.playSourceInstance(source);
        assertEquals(AudioSource.Status.Stopped, source.getStatus());
        assertEquals(-1, source.getChannel());
    }
}
