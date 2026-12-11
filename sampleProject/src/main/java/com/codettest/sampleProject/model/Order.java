package com.codettest.sampleProject.model;

import org.springframework.stereotype.Component;

/**
 * Interview: a plain Spring bean, not an entity. It is here to show bean creation.
 * The print runs once at startup because the scope is singleton.
 *
 * Follow-up questions:
 *
 * Q: Why is the message printed once and not per request?
 * A: Singleton is the default scope. Spring creates the bean when the context
 *    starts. @Scope("prototype") would create one per injection, and
 *    @Lazy would delay creation until first use.
 *
 * Q: What if this became an @Entity?
 * A: The table name ORDER is a SQL keyword, like USER. It would need
 *    @Table(name = "orders").
 *
 * Q: Constructor or @PostConstruct for startup work?
 * A: @PostConstruct. It runs after injection, so injected fields are ready.
 *    In a constructor only the constructor arguments are.
 */
@Component
public class Order {
    public Order() {
        System.out.println("order intialized");
    }
}
