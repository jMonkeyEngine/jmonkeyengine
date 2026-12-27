package com.jme3.descriptors;

import java.util.function.Function;

/**
 * Supplies the resources bound to one layout binding. Each time a {@link DescriptorSet}
 * is {@link DescriptorSet#update() updated}, {@link #apply} is called for every
 * descriptor of the binding; any artifact not {@link Object#equals equal} to the one
 * currently bound in that set is then written to the device by the set's backend.
 * <p>
 * Artifacts should therefore be immutable, API-agnostic snapshots of what the device needs,
 * such as {@link BufferArtifact} or {@link ImageArtifact}, rather than the live resource:
 * a resource that changed internally (e.g. reallocated its buffer) would otherwise
 * still compare equal to itself. Backends decide how to write each kind of artifact.
 *
 * @param <E> resource type
 * @param <T> artifact type
 */
public interface BindingLogic <E, T> extends Function<E, T> {}
