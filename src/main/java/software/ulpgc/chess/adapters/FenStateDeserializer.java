package software.ulpgc.chess.adapters;

import software.ulpgc.chess.domain.model.Color;
import software.ulpgc.chess.domain.model.Square;
import software.ulpgc.chess.domain.model.State;
import software.ulpgc.chess.ports.StateDeserializer;

public class FenStateDeserializer implements StateDeserializer {

    @Override
    public State deserialize(String value) {
        return deserialize(value.split(" "));
    }

    private State deserialize(String[] fields) {
        return new State(
                fields[1].equals("w") ? Color.White : Color.Black,
                fields[2].contains("K"),
                fields[2].contains("Q"),
                fields[2].contains("k"),
                fields[2].contains("q"),
                fields[3].equals("-") ? null : Square.at(fields[3]),
                Integer.parseInt(fields[4]),
                Integer.parseInt(fields[5])
        );
    }
}
