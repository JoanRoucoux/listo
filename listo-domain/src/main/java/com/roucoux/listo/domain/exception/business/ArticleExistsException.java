package com.roucoux.listo.domain.exception.business;

public class ArticleExistsException extends BusinessException {
    public ArticleExistsException() {
        super("article-exists", "An article with this name already exists");
    }
}
