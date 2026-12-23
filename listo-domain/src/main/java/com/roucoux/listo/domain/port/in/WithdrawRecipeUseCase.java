package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ListContent;
import java.util.UUID;

public interface WithdrawRecipeUseCase {

    ListContent withdraw(UUID memberId, UUID storeId, UUID recipeId);
}
