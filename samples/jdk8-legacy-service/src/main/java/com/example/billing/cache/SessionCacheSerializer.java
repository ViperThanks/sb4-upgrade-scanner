package com.example.billing.cache;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;

public class SessionCacheSerializer {

    private final Kryo kryo = new Kryo();

    public byte[] serialize(Object session) {
        Output output = new Output(4096);
        kryo.writeClassAndObject(output, session);
        return output.toBytes();
    }

    public Object deserialize(byte[] bytes) {
        return kryo.readClassAndObject(new Input(bytes));
    }
}
