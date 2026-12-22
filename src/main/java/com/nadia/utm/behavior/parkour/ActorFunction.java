package com.nadia.utm.behavior.parkour;

import com.nadia.utm.behavior.parkour.gear.Gear;
import net.minecraft.client.player.LocalPlayer;

import java.util.List;
import java.util.function.Consumer;

import static com.nadia.utm.behavior.parkour.States.powerslide;

public interface ActorFunction {
    List<ActorFunction> ALL = List.of(
            of(Queries::step, Queries::reset),
            of(player -> Dash.step(), Dash::reset),
            powerslide,
            of(Dropdown::step, Dropdown::reset),
            of(Climb::step, Climb::reset),
            of(Wallrun::step, Wallrun::reset),
            of(player -> {
            }, Landing::reset),
            of(Coil::step, Coil::reset),
            of(Gear::step, () -> {
            }),
            of(Sounds::step, Sounds::reset)
    );

    void step(LocalPlayer player);

    void reset();

    static ActorFunction of(Consumer<LocalPlayer> step, Runnable reset) {
        return new ActorFunction() {
            @Override
            public void step(LocalPlayer player) {
                step.accept(player);
            }

            @Override
            public void reset() {
                reset.run();
            }
        };
    }
}
