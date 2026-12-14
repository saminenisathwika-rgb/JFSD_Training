package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class CustomerService {
    private final Map<String, Customer> customers = new LinkedHashMap<>();

    public Customer register(Customer customer) {
        Objects.requireNonNull(customer, "Customer cannot be null");
        customers.put(customer.getId(), customer);
        return customer;
    }

    public Customer findById(String id) {
        return customers.get(id);
    }

    public Collection<Customer> getAll() {
        return Collections.unmodifiableCollection(customers.values());
    }

    public void topUpWallet(Customer customer, Money amount) {
        Objects.requireNonNull(customer, "Customer cannot be null");
        customer.topUpWallet(amount);
    }
}
