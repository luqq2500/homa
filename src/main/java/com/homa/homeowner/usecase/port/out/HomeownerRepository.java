package com.homa.homeowner.usecase.port.out;

import com.homa.homeowner.domain.Homeowner;
import java.util.Optional;

public interface HomeownerRepository {

    Optional<Homeowner> findByAccount(String account);

    void save(Homeowner homeowner);
}
