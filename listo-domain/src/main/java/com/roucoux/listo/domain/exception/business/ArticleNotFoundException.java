package com.roucoux.listo.domain.exception.business;

public class ArticleNotFoundException extends BusinessException {
    public ArticleNotFoundException() {
        super("article-not-found", "The article does not exist in this household");
    }
}
