package com.jon.serviceflow.workorder.domain;

import static com.jon.serviceflow.workorder.WorkOrderStatus.CANCELLED;
import static com.jon.serviceflow.workorder.WorkOrderStatus.COMPLETED;
import static com.jon.serviceflow.workorder.WorkOrderStatus.IN_PROGRESS;
import static com.jon.serviceflow.workorder.WorkOrderStatus.NEW;
import static com.jon.serviceflow.workorder.WorkOrderStatus.SCHEDULED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class WorkOrderTransitionPolicyTest {

    private static final Set<Transition> ALLOWED = Set.of(
            new Transition(NEW, SCHEDULED),
            new Transition(NEW, CANCELLED),
            new Transition(SCHEDULED, NEW),
            new Transition(SCHEDULED, IN_PROGRESS),
            new Transition(SCHEDULED, CANCELLED),
            new Transition(IN_PROGRESS, COMPLETED),
            new Transition(IN_PROGRESS, CANCELLED));

    private final WorkOrderTransitionPolicy policy = new WorkOrderTransitionPolicy();

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allStatusPairs")
    void definesEveryPossibleStatusPair(
            WorkOrderStatus current, WorkOrderStatus target, boolean expectedAllowed) {
        assertThat(policy.isAllowed(current, target)).isEqualTo(expectedAllowed);
    }

    @ParameterizedTest(name = "allows {0} -> {1}")
    @MethodSource("allowedTransitions")
    void acceptsEveryAllowedTransition(WorkOrderStatus current, WorkOrderStatus target) {
        assertThatCode(() -> policy.requireAllowed(current, target)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "rejects {0} -> {1}")
    @MethodSource("deniedTransitions")
    void rejectsEveryDeniedTransitionWithStableConflict(
            WorkOrderStatus current, WorkOrderStatus target) {
        assertThatThrownBy(() -> policy.requireAllowed(current, target))
                .isInstanceOfSatisfying(
                        InvalidWorkOrderStatusTransitionException.class,
                        exception -> {
                            assertThat(exception.errorCode()).isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
                            assertThat(exception.getMessage()).contains(current.name(), target.name());
                        });
    }

    @Test
    void terminalStatusesHaveNoTargets() {
        assertThat(policy.allowedTargets(COMPLETED)).isEmpty();
        assertThat(policy.allowedTargets(CANCELLED)).isEmpty();
    }

    @Test
    void lifecycleMatrixContainsSevenAllowedAndEighteenDeniedPairs() {
        int pairCount = WorkOrderStatus.values().length * WorkOrderStatus.values().length;

        assertThat(ALLOWED).hasSize(7);
        assertThat(pairCount - ALLOWED.size()).isEqualTo(18);
    }

    @Test
    void exposedAllowedTargetsAreImmutableAndExact() {
        assertThat(policy.allowedTargets(NEW)).containsExactlyInAnyOrder(SCHEDULED, CANCELLED);
        assertThat(policy.allowedTargets(SCHEDULED)).containsExactlyInAnyOrder(NEW, IN_PROGRESS, CANCELLED);
        assertThat(policy.allowedTargets(IN_PROGRESS)).containsExactlyInAnyOrder(COMPLETED, CANCELLED);
        assertThatThrownBy(() -> policy.allowedTargets(NEW).add(COMPLETED))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullStatusesFailFastAsProgrammingErrors() {
        assertThatThrownBy(() -> policy.isAllowed(null, NEW))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("current status is required");
        assertThatThrownBy(() -> policy.isAllowed(NEW, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("target status is required");
    }

    private static Stream<Arguments> allStatusPairs() {
        return Stream.of(WorkOrderStatus.values()).flatMap(current -> Stream.of(WorkOrderStatus.values())
                .map(target -> Arguments.of(current, target, ALLOWED.contains(new Transition(current, target)))));
    }

    private static Stream<Arguments> allowedTransitions() {
        return ALLOWED.stream().map(transition -> Arguments.of(transition.current(), transition.target()));
    }

    private static Stream<Arguments> deniedTransitions() {
        return allStatusPairs().filter(arguments -> !(boolean) arguments.get()[2]);
    }

    private record Transition(WorkOrderStatus current, WorkOrderStatus target) {}
}
